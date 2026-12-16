"""Build the settings resource overlay using the tested firmware's own labels."""
from hashlib import sha256
from zipfile import ZIP_DEFLATED, ZipFile
from os import environ, name
from pathlib import Path
from shutil import copytree
import re
from subprocess import PIPE, run
from xml.sax.saxutils import escape

SETTINGS_SHA = "899183e330f23e79fcb6ab4845817c36a030b1c482263ff03d14d74bbeb9029a"
APK_NAME = "OnnManualFormats.apk"
MODES = (("auto", "auto"), ("never", "none"), ("passthrough", "passthrough"),
         ("always", "always"), ("manual", "manual"))


def write_values(dump, res):
    # AAPT2 references to the target APK's private strings resolve in the
    # overlay package at run time. Give the overlay its own localized strings.
    values = {}
    current = None
    wanted = {label for _, label in MODES}
    for line in dump.splitlines():
        if line.startswith("    resource "):
            match = re.search(r" string/surround_sound_(\w+)_summary$", line)
            current = match[1] if match and match[1] in wanted else None
        elif current:
            match = re.fullmatch(r'      \(([a-zA-Z0-9-]*)\) "(.*)"', line)
            if match:
                locale, text = match.groups()
                values.setdefault(locale, {})[current] = text
    if set(values.get("", {})) != wanted:
        raise ValueError("Expected five stock surround labels in the default locale")
    for locale, labels in values.items():
        path = res / ("values-" + locale if locale else "values")
        path.mkdir(parents=True, exist_ok=True)
        lines = ["<resources>"]
        for key, text in sorted(labels.items()):
            text = escape(text).replace('"', r'\"')
            lines.append(f'    <string name="format_{key}" formatted="false">"{text}"</string>')
        if not locale:
            lines.append('    <string-array name="surround_sound_entries">')
            lines.extend(f"        <item>@string/format_{key}</item>" for _, key in MODES)
            lines.append("    </string-array>")
            lines.append('    <string-array name="surround_sound_entry_values" translatable="false">')
            lines.extend(f"        <item>{mode}</item>" for mode, _ in MODES)
            lines.append("    </string-array>")
        lines.append("</resources>")
        (path / "formats.xml").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Included {len(values)} stock label configurations")


def write_screen(aapt, apk, dump, res):
    """Reconstruct the verified screen and redirect only the formats row."""
    import csv
    import io
    from xml.etree import ElementTree as ET

    android = "http://schemas.android.com/apk/res/android"
    ET.register_namespace("android", android)
    a = "{" + android + "}"
    tree = run([aapt, "dump", "xmltree", "--file", "res/xml/advanced_sound.xml", str(apk)],
               check=True, stdout=PIPE).stdout.decode("utf-8")
    ids = dict(re.findall(r"^    resource (0x[0-9a-f]+) ([a-z]+/\w+)", dump, re.M))
    used = set()
    screen = None
    for line in tree.splitlines():
        if line.startswith("N:"):
            continue
        match = re.fullmatch(r"\s*E: (\w+) \(line=\d+\)", line)
        if match:
            if screen is None:
                screen = node = ET.Element(match[1])
            else:
                node = ET.SubElement(screen, match[1])
            continue
        attr = re.fullmatch(r'\s*A: http://schemas.android.com/apk/res/android:(\w+)\(0x[\da-f]+\)=(.+)', line)
        if not attr:
            raise ValueError("Unexpected preference attribute: " + line)
        value = attr[2].split(" (Raw:")[0].strip('"')
        if value.startswith("@0x"):
            name = ids[value[1:]]
            used.add(name)
            value = "@" + name
        node.set(a + attr[1], value)

    row = next(n for n in screen if n.get(a+"key") == "surround_passthrough")
    assert row.tag == "ListPreference" and len(screen) == 15
    # AndroidX still finds the original ListPreference by key. Keep it inside
    # a nested screen with an explicit Intent so clicks open only our picker.
    dest = ET.Element("PreferenceScreen", {a+"key": "onn_select_formats",
                      a+"title": row.get(a+"title"), a+"persistent": "false"})
    ET.SubElement(dest, "intent", {a+"targetPackage": "io.mihir.onn.formatpicker",
                                  a+"targetClass": "io.mihir.onn.formatpicker.Picker"})
    screen.insert(list(screen).index(row), dest)
    screen.remove(row)
    dest.append(row)
    ET.ElementTree(screen).write(res / "xml/advanced_sound.xml", encoding="utf-8", xml_declaration=True)

    # Package the referenced resources locally. Cross-package private
    # references are remapped by Android and can otherwise be unresolved.
    tables = {"": ET.Element("resources")}
    blocks = re.split(r"^    resource 0x[0-9a-f]+ ", dump, flags=re.M)
    blocks = {v.splitlines()[0].split()[0]:v.splitlines()[1:] for v in blocks[1:]}
    for key in sorted(used):
        if not key.startswith("array/") or key.startswith("array/surround_sound_"):
            continue
        raw = " ".join(t.strip() for t in blocks[key][1:]).strip()
        if not raw.startswith("[") or not raw.endswith("]"):
            raise ValueError(key + " unexpected array: " + raw[:80])
        array = ET.SubElement(tables[""], "string-array", name=key.split("/")[1])
        for val in next(csv.reader(io.StringIO(raw[1:-1]), skipinitialspace=True)):
            if val.startswith("@string/"):
                used.add(val[1:])
            ET.SubElement(array, "item").text = val
    for key in sorted(used):
        if not key.startswith("string/"):
            continue
        for line in blocks[key]:
            match = re.fullmatch(r'      \(([a-zA-Z0-9-]*)\) "(.*)"', line)
            if not match:
                continue
            locale, text = match.groups()
            entry = ET.SubElement(tables.setdefault(locale, ET.Element("resources")),
                                  "string", name=key.split("/")[1], formatted="false")
            entry.text = '"' + text.replace('"', r'\"') + '"'
    for locale, table in tables.items():
        path = res / ("values-" + locale if locale else "values")
        path.mkdir(exist_ok=True)
        ET.ElementTree(table).write(path / "screen.xml", encoding="utf-8", xml_declaration=True)



def build_menu(root, work, options, java):
    if sha256(options.settings_apk.read_bytes()).hexdigest() != SETTINGS_SHA:
        raise ValueError("The settings app does not match the tested YOC firmware")
    tools = options.build_tools
    ext = ".exe" if name == "nt" else ""
    aapt = str(tools / ("aapt2" + ext))
    dump = run([aapt, "dump", "resources", str(options.settings_apk)],
               stdout=PIPE, check=True).stdout.decode("utf-8")
    res = work / "res"
    copytree(root / "overlay" / "res", res)
    write_values(dump, res)
    write_screen(aapt, options.settings_apk, dump, res)
    run([aapt, "compile", "--dir", str(res), "-o", str(work / "resources.zip")], check=True)
    run([aapt, "link", "-I", str(options.framework_res),
         "--manifest", str(root / "overlay" / "AndroidManifest.xml"),
         "--no-resource-deduping", "--no-resource-removal", "-o", str(work / "raw.apk"),
         str(work / "resources.zip")], check=True)
    return sign_apk(work, APK_NAME, options, java)


def build_picker(root, work, options, java, javac):
    src = root / "picker"
    out = work / "picker"
    out.mkdir()
    tools = options.build_tools
    ext = ".exe" if name == "nt" else ""
    aapt = str(tools / ("aapt2" + ext))
    run([javac, "--release", "8", "-encoding", "UTF-8", "-cp", str(options.android_jar),
         "-d", str(out), str(src / "Picker.java"), str(src / "Watchdog.java")], check=True)
    run([java, "-cp", str(options.d8_jar), "com.android.tools.r8.D8", "--min-api", "34",
         "--lib", str(options.android_jar), "--output", str(out),
         *map(str, sorted(out.rglob("*.class")))], check=True)
    run([aapt, "compile", "--dir", str(src / "res"), "-o", str(out / "resources.zip")], check=True)
    run([aapt, "link", "-I", str(options.framework_res),
         "--manifest", str(src / "AndroidManifest.xml"),
         "-o", str(out / "raw.apk"), str(out / "resources.zip")], check=True)
    with ZipFile(out / "raw.apk", "a", compression=ZIP_DEFLATED) as apk:
        apk.write(out / "classes.dex", "classes.dex")
    return sign_apk(out, "OnnFormatPicker.apk", options, java)


def sign_apk(work, filename, options, java):
    tools = options.build_tools
    ext = ".exe" if name == "nt" else ""
    apk = work / filename
    run([str(tools / ("zipalign" + ext)), "4", str(work / "raw.apk"), str(apk)], check=True)
    signer = [java, "-jar", str(tools / "lib" / "apksigner.jar")]
    if not environ.get("ONN_MENU_STOREPASS"):
        raise ValueError("Set ONN_MENU_STOREPASS for the menu signing key")
    run(signer + ["sign", "--ks", str(options.keystore), "--ks-pass", "env:ONN_MENU_STOREPASS",
                  "--v4-signing-enabled", "false", str(apk)], check=True)
    run(signer + ["verify", str(apk)], check=True)
    return apk
