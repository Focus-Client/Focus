package unlegit.focus.core.gui.alt.comp;

import java.io.File;
import java.io.PrintWriter;

public final class SessionDownload {

    private SessionDownload() {
    }

    public static class Result {
        public boolean ok;
        public File file;
        public String error;
    }

    public static Result download(Alt alt) {
        Result result = new Result();

        String content = null;
        if (alt.refreshToken != null && !alt.refreshToken.isEmpty()) {
            content = alt.refreshToken;
        } else if (alt.token != null && !alt.token.isEmpty() && !alt.token.equals("0")
                && !alt.token.equals("-")) {
            String uuid = alt.uuid != null ? alt.uuid.replace("-", "") : "";
            content = (alt.username != null ? alt.username : "account") + ":" + uuid + ":" + alt.token;
        }

        if (content == null) {
            result.error = "No stored session for this account";
            return result;
        }

        File dir = new File(System.getProperty("user.home", "."), "Downloads");
        if (!dir.isDirectory()) {
            dir = new File(System.getProperty("user.home", "."));
        }

        String name = alt.username != null ? alt.username.replaceAll("[^A-Za-z0-9._-]", "_") : "account";
        File file = new File(dir, name + "-session.txt");

        try (PrintWriter writer = new PrintWriter(file, "UTF-8")) {
            writer.println(content);
        } catch (Exception e) {
            result.error = "Could not write session file";
            return result;
        }

        result.ok = true;
        result.file = file;
        return result;
    }
}
