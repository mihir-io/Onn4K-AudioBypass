import java.util.HashMap;
import java.util.Map;
import java.lang.reflect.Method;

public final class SetParam {
    public static void main(String[] args) throws Exception {
        Class<?> audio = Class.forName("android.media.AudioSystem");
        Method set = audio.getMethod("setParameters", String.class);
        if (args.length == 2 && args[0].equals("--manual")) {
            refreshManual(audio, set, args[1]);
            return;
        }
        if (args.length > 0) {
            int result = (Integer) set.invoke(null, args[0]);
            System.out.println("setParameters(" + args[0] + ") = " + result);
            if (result != 0) System.exit(1);
        }
        String key = args.length > 1 ? args[1] : "digital_output_format";
        Object value = audio.getMethod("getParameters", String.class).invoke(null, key);
        System.out.println("getParameters(" + key + ") = " + value);
    }

    // One startup refresh after this module's audio restart. Reapply the
    // framework's existing list and invalidate stale in-memory profiles.
    // No persistent settings are written and no companion module is needed.
    private static void refreshManual(Class<?> audio, Method set, String formats) throws Exception {
        if (!formats.matches("([0-9]{1,3}(,[0-9]{1,3})*)?"))
            throw new IllegalArgumentException("Unexpected surround format list");
        int usage = audio.getField("FOR_ENCODED_SURROUND").getInt(null);
        int manual = audio.getField("FORCE_ENCODED_SURROUND_MANUAL").getInt(null);
        Method policy = audio.getMethod("getForceUse", int.class);
        if ((Integer) policy.invoke(null, usage) != manual) return;
        if ((Integer) set.invoke(null, "hal_param_digital_audio_subformat=" + formats + ";hdmi_format=7") != 0)
            throw new IllegalStateException("Could not replay manual audio mode");
        Map<Integer, Boolean> table = new HashMap<>();
        audio.getMethod("getSurroundFormats", Map.class).invoke(null, table);
        Boolean ddp = table.get(6);
        if (ddp == null || (Integer) policy.invoke(null, usage) != manual) return;
        Method toggle = audio.getMethod("setSurroundFormatEnabled", int.class, boolean.class);
        try {
            if ((Integer) toggle.invoke(null, 6, !ddp) != 0)
                throw new IllegalStateException("Could not refresh audio profiles");
        } finally {
            if ((Integer) toggle.invoke(null, 6, ddp) != 0)
                throw new IllegalStateException("Could not restore DD+ state");
        }
    }
}
