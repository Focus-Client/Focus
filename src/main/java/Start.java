import net.minecraft.client.main.Main;

import java.io.File;
import java.util.Arrays;

public class Start {

    // this shud really run from users .minecraft dir at least for prod build
    public static void main(String[] args) throws Exception
    {
        Main.main(concat(new String[]{"--version", "Vanilla", "--accessToken", "0", "--assetsDir", assetsDir(), "--assetIndex", "1.8", "--userProperties", "{}"}, args));
    }

    private static String assetsDir()
    {
        String d = System.getenv("APPDATA");
        if (d == null) return "assets";

        File dir = new File(d, ".minecraft/assets");
        return dir.isDirectory() ? dir.getAbsolutePath() : "assets";
    }

    public static <T> T[] concat(T[] first, T[] second)
    {
        T[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
