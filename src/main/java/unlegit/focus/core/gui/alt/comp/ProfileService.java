package unlegit.focus.core.gui.alt.comp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.util.Session;
import unlegit.focus.utilities.impl.client.NetworkUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ProfileService {

    private static final String PROFILE = "https://api.minecraftservices.com/minecraft/profile";
    private static final String SKINS = PROFILE + "/skins";
    private static final String NAME = PROFILE + "/name/";

    private ProfileService() {
    }

    public static class Resolved {
        public String mcToken;
        public String username;
        public String uuid;
        public String refreshToken;
        public String error;

        public boolean isGood() {
            return mcToken != null && !mcToken.isEmpty();
        }
    }

    public static class Result {
        public boolean ok;
        public String error;
        public String mcToken;
        public String username;
        public String uuid;
        public String refreshToken;

        static Result failure(String error) {
            Result result = new Result();
            result.error = error;
            return result;
        }
    }

    public static Resolved resolve(Alt alt) {
        Resolved resolved = new Resolved();
        if (alt == null || alt.type == null) {
            resolved.error = "Unknown account";
            return resolved;
        }

        try {
            switch (alt.type) {
                case MICROSOFT:
                case BROWSER:
                case COOKIE:
                    if (alt.refreshToken == null || alt.refreshToken.isEmpty()) {
                        resolved.error = "No refresh token stored";
                        return resolved;
                    }
                    MicrosoftOAuthTranslation.LoginData data =
                            MicrosoftOAuthTranslation.login(alt.refreshToken);
                    if (!data.isGood()) {
                        resolved.error = "Microsoft token expired / invalid";
                        return resolved;
                    }
                    resolved.mcToken = data.mcToken;
                    resolved.username = data.username;
                    resolved.uuid = data.uuid;
                    resolved.refreshToken = data.newRefreshToken != null
                            ? data.newRefreshToken : alt.refreshToken;
                    return resolved;

                case TOKEN:
                case SESSION:
                    if (alt.refreshToken != null && !alt.refreshToken.isEmpty()) {
                        MicrosoftOAuthTranslation.LoginData oauth =
                                MicrosoftOAuthTranslation.login(alt.refreshToken);
                        if (oauth.isGood()) {
                            resolved.mcToken = oauth.mcToken;
                            resolved.username = oauth.username;
                            resolved.uuid = oauth.uuid;
                            resolved.refreshToken = oauth.newRefreshToken != null
                                    ? oauth.newRefreshToken : alt.refreshToken;
                            return resolved;
                        }
                    }
                    SessionIdLogin.LoginResult login =
                            SessionIdLogin.login(alt.token != null ? alt.token : "");
                    resolved.mcToken = login.mcAccessToken;
                    resolved.username = login.name;
                    resolved.uuid = login.uuid;
                    return resolved;

                case LAUNCHER:
                    Session launcher = AltRepository.get().getLauncherSession();
                    if (launcher != null) {
                        resolved.mcToken = launcher.getToken();
                        resolved.username = launcher.getUsername();
                        resolved.uuid = launcher.getPlayerID();
                    } else {
                        Session current = Minecraft.getMinecraft().getSession();
                        if (current != null && alt.username != null
                                && alt.username.equalsIgnoreCase(current.getUsername())) {
                            resolved.mcToken = current.getToken();
                            resolved.username = current.getUsername();
                            resolved.uuid = current.getPlayerID();
                        }
                    }
                    if (resolved.mcToken == null || resolved.mcToken.isEmpty()
                            || resolved.mcToken.equals("0") || resolved.mcToken.equals("-")) {
                        resolved.error = "No launcher session available";
                        return resolved;
                    }
                    return resolved;

                default:
                    resolved.error = "Cracked accounts cannot be changed";
                    return resolved;
            }
        } catch (Exception e) {
            resolved.error = e.getMessage() != null ? e.getMessage() : "Authentication failed";
            return resolved;
        }
    }

    public static Result refresh(Alt alt) {
        Resolved resolved = resolve(alt);
        if (!resolved.isGood()) {
            return Result.failure(resolved.error);
        }

        Result result = new Result();
        result.ok = true;
        result.mcToken = resolved.mcToken;
        result.username = resolved.username;
        result.uuid = resolved.uuid;
        result.refreshToken = resolved.refreshToken;
        return result;
    }

    public static Result setName(Alt alt, String name) {
        String clean = name == null ? "" : name.trim();
        if (!clean.matches("[A-Za-z0-9_]{3,16}")) {
            return Result.failure("Name must be 3-16 letters, numbers or _");
        }

        Resolved resolved = resolve(alt);
        if (!resolved.isGood()) {
            return Result.failure(resolved.error);
        }

        NetworkUtils.Response response = NetworkUtils.putBearer(NAME + clean, resolved.mcToken);
        JsonObject json = parse(response.body);

        if (response.isOk() && json != null && json.has("name")) {
            Result result = new Result();
            result.ok = true;
            result.mcToken = resolved.mcToken;
            result.username = json.get("name").getAsString();
            result.uuid = json.has("id") ? json.get("id").getAsString() : resolved.uuid;
            result.refreshToken = resolved.refreshToken;
            return result;
        }

        return Result.failure(errorMessage(response, json, "Could not change name"));
    }

    public static Result setSkin(Alt alt, File file) {
        if (file == null || !file.isFile()) {
            return Result.failure("Select a PNG file");
        }

        BufferedImage image;
        try {
            image = ImageIO.read(file);
        } catch (Exception e) {
            return Result.failure("Could not read that image");
        }

        if (image == null) {
            return Result.failure("Could not read that image");
        }

        if (image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) {
            return Result.failure("Skin must be a 64x64 PNG");
        }

        File upload = file;
        if (image.getHeight() == 32) {
            BufferedImage converted = new ImageBufferDownload().parseUserSkin(image);
            if (converted == null) {
                return Result.failure("Could not convert that skin");
            }
            try {
                upload = File.createTempFile("focus-skin", ".png");
                ImageIO.write(converted, "png", upload);
                upload.deleteOnExit();
                image = converted;
            } catch (Exception e) {
                return Result.failure("Could not prepare that skin");
            }
        }

        Resolved resolved = resolve(alt);
        if (!resolved.isGood()) {
            return Result.failure(resolved.error);
        }

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("variant", isSlim(image) ? "slim" : "classic");

        NetworkUtils.Response response =
                NetworkUtils.postBearerMultipart(SKINS, resolved.mcToken, fields, "file", upload);
        JsonObject json = parse(response.body);

        if (response.isOk()) {
            Result result = new Result();
            result.ok = true;
            result.mcToken = resolved.mcToken;
            result.username = resolved.username;
            result.uuid = resolved.uuid;
            result.refreshToken = resolved.refreshToken;
            return result;
        }

        return Result.failure(errorMessage(response, json, "Could not change skin"));
    }

    private static boolean isSlim(BufferedImage image) {
        if (image.getWidth() < 64 || image.getHeight() < 64) {
            return false;
        }
        return ((image.getRGB(54, 20) >> 24) & 0xFF) == 0;
    }

    private static JsonObject parse(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        try {
            return new JsonParser().parse(body).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    private static String errorMessage(NetworkUtils.Response response, JsonObject json, String fallback) {
        if (json != null) {
            if (json.has("errorMessage") && !json.get("errorMessage").isJsonNull()) {
                return json.get("errorMessage").getAsString();
            }
            if (json.has("error") && !json.get("error").isJsonNull()) {
                String error = json.get("error").getAsString();
                if (json.has("error_description") && !json.get("error_description").isJsonNull()) {
                    return error + ": " + json.get("error_description").getAsString();
                }
                return error;
            }
        }
        if (response.code == 401 || response.code == 403) {
            return "Minecraft rejected the token";
        }
        if (response.code == -1 && response.body != null && !response.body.isEmpty()) {
            return response.body;
        }
        return fallback + " (HTTP " + response.code + ")";
    }
}
