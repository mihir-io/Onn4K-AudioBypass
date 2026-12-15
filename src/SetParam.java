public final class SetParam {
    public static void main(String[] args) throws Exception {
        Class<?> audioSystem = Class.forName("android.media.AudioSystem");
        if (args.length > 0) {
            int result = (Integer) audioSystem.getMethod("setParameters", String.class)
                .invoke(null, args[0]);
            System.out.println("setParameters(" + args[0] + ") = " + result);
            if (result != 0) {
                System.exit(1);
            }
        }
        String query = args.length > 1 ? args[1] : "digital_output_format";
        Object result = audioSystem.getMethod("getParameters", String.class).invoke(null, query);
        System.out.println("getParameters(" + query + ") = " + result);
    }
}
