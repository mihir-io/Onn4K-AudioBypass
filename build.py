from argparse import ArgumentParser
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile


def main():
    parser = ArgumentParser(description="Build the standalone onn. passthrough module.")
    parser.add_argument("--d8-jar", required=True, type=Path, help="Path to the Android D8 or R8 JAR")
    parser.add_argument("--java-bin", type=Path, help="JDK bin directory if Java is not on PATH")
    options = parser.parse_args()

    root = Path(__file__).resolve().parent
    module = root / "module"
    properties = dict(
        line.split("=", 1)
        for line in (module / "module.prop").read_text(encoding="utf-8").splitlines()
    )

    output = root / "build"
    output.mkdir(exist_ok=True)
    release = output / f'{properties["id"]}-{properties["version"]}.zip'
    java = str(options.java_bin / "java") if options.java_bin else "java"
    javac = str(options.java_bin / "javac") if options.java_bin else "javac"
    with TemporaryDirectory() as temporary:
        work = Path(temporary)
        run([javac, "--release", "8", "-d", str(work), str(root / "src" / "SetParam.java")],
            check=True)
        run([java, "-cp", str(options.d8_jar), "com.android.tools.r8.D8", "--min-api", "26",
             "--output", str(work), str(work / "SetParam.class")], check=True)
        with ZipFile(release, "w", compression=ZIP_DEFLATED) as archive:
            for file in sorted(module.rglob("*")):
                if file.is_file():
                    archive.write(file, file.relative_to(module).as_posix())
            archive.write(work / "classes.dex", "setparam.dex")
    print(release)


if __name__ == "__main__":
    main()
