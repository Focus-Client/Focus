package unlegit.focus.core.gui.alt.comp;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class CookieLogin {

    private static final String CLIENT_ID = "00000000402b5328";
    private static final String REDIRECT_URI = "https://login.live.com/oauth20_desktop.srf";
    private static final String SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
    private static final String AUTHORIZE = "https://login.live.com/oauth20_authorize.srf";
    private static final String SISU = "https://sisu.xboxlive.com/connect/XboxLive/?state=login"
            + "&cobrandId=8058f65d-ce06-4c30-9559-473c9275a65d"
            + "&tid=896928775"
            + "&ru=https%3A%2F%2Fwww.minecraft.net%2Fen-us%2Flogin"
            + "&aid=1142970254";

    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private static final Gson GSON = new Gson();

    private CookieLogin() {
    }

    public static class Result {
        public String refreshToken;
        public String accessToken;
        public String error;

        public boolean isGood() {
            return refreshToken != null && !refreshToken.isEmpty();
        }
    }

    public static Result login(File file) {
        Result result = new Result();

        String text;
        try {
            text = readCookieText(file);
        } catch (Exception e) {
            result.error = "Could not read cookie file";
            return result;
        }

        if (applyDirectToken(text, result)) {
            return result;
        }

        Map<String, String> cookies = parseCookies(text);
        if (cookies.isEmpty()) {
            result.error = "No Microsoft cookies found";
            return result;
        }

        String location = follow(authorizeUrl(true), cookies);
        Map<String, String> params = parseLocation(location);

        if (location != null && !params.isEmpty() && isInteractionError(params)) {
            location = sisu(cookies);
            params = parseLocation(location);
        }

        if (location == null || params.isEmpty()) {
            result.error = "Cookies expired or invalid";
            return result;
        }

        result.accessToken = params.get("access_token");
        result.refreshToken = params.get("refresh_token");

        if (!result.isGood()) {
            String error = params.get("error");
            String description = params.get("error_description");
            if (error != null && !error.isEmpty()) {
                if (isInteractionError(params)) {
                    result.error = "Cookies expired/invalid - sign in again and re-export";
                } else {
                    result.error = "Microsoft: " + error
                            + (description != null && !description.isEmpty() ? " - " + description : "");
                }
            } else if (result.accessToken != null && !result.accessToken.isEmpty()) {
                result.error = "Microsoft did not return a refresh token";
            } else {
                result.error = "Cookies expired or invalid";
            }
        }

        return result;
    }

    private static String sisu(Map<String, String> cookies) {
        String location = SISU;

        try {
            for (int hop = 0; hop < 8 && location != null; hop++) {
                String cookieHeader = cookieHeader(cookies);

                HttpsURLConnection connection = (HttpsURLConnection) new URL(location).openConnection();
                connection.setRequestMethod("GET");
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
                connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
                connection.setRequestProperty("User-Agent", USER_AGENT);
                connection.setRequestProperty("Cookie", cookieHeader);

                int code = connection.getResponseCode();
                mergeSetCookies(connection.getHeaderFields(), cookies);

                String next = connection.getHeaderField("Location");
                connection.disconnect();

                if (next == null) {
                    return null;
                }

                if (next.contains("accessToken=")) {
                    String at = next.split("accessToken=")[1].split("[&#]")[0];
                    String decoded = new String(Base64.getUrlDecoder().decode(
                            at.split("\\.")[1]), StandardCharsets.UTF_8);
                    JsonObject obj = GSON.fromJson(decoded, JsonObject.class);
                    return REDIRECT_URI + "#access_token=" + at;
                }

                if (next.contains("error=")) {
                    return next;
                }

                location = next.replace(" ", "%20");
            }
        } catch (Exception e) {
            return null;
        }

        return null;
    }

    private static boolean applyDirectToken(String text, Result result) {
        if (text == null) {
            return false;
        }

        String trimmed = text.trim();
        if (trimmed.isEmpty() || trimmed.contains("\t")) {
            return false;
        }

        for (String rawLine : trimmed.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }

            int equals = line.indexOf('=');
            if (equals > 0) {
                String key = line.substring(0, equals).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(equals + 1).trim();
                if (value.isEmpty()) {
                    continue;
                }
                if (key.equals("refresh_token") || key.equals("refreshtoken")) {
                    result.refreshToken = value;
                    return true;
                }
                if (key.equals("access_token") || key.equals("accesstoken")
                        || key.equals("token") || key.equals("session")
                        || key.equals("cookie")) {
                    result.accessToken = SessionIdLogin.extractMinecraftToken(value);
                    return true;
                }
            }
        }

        if (trimmed.contains("\n")) {
            return false;
        }

        if (trimmed.startsWith("M.C")) {
            result.refreshToken = trimmed.split("\\s+")[0];
            return true;
        }

        if (trimmed.contains(":") && !trimmed.contains("=")) {
            String token = SessionIdLogin.extractMinecraftToken(trimmed);
            if (token != null && token.length() > 20) {
                result.accessToken = token;
                return true;
            }
        }

        if (trimmed.startsWith("eyJ") || (trimmed.length() > 50 && !trimmed.contains(" ")
                && !trimmed.contains(";"))) {
            result.accessToken = trimmed;
            return true;
        }

        return false;
    }

    private static String authorizeUrl(boolean silent) {
        return AUTHORIZE
                + "?client_id=" + CLIENT_ID
                + "&response_type=token"
                + "&redirect_uri=" + encode(REDIRECT_URI)
                + "&scope=" + encode(SCOPE)
                + (silent ? "&prompt=none" : "");
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (Exception e) {
            return value;
        }
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, "UTF-8");
        } catch (Exception e) {
            return value;
        }
    }

    private static String readCookieText(File file) throws IOException {
        String name = file.getName().toLowerCase(Locale.ROOT);

        if (name.endsWith(".zip")) {
            try (ZipInputStream zip = new ZipInputStream(new FileInputStream(file))) {
                ZipEntry entry;
                String fallback = null;
                byte[] buffer = new byte[4096];
                while ((entry = zip.getNextEntry()) != null) {
                    if (entry.isDirectory()) {
                        continue;
                    }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    int read;
                    while ((read = zip.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                    String content = new String(out.toByteArray(), StandardCharsets.UTF_8);
                    if (entry.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) {
                        return content;
                    }
                    if (fallback == null) {
                        fallback = content;
                    }
                }
                return fallback != null ? fallback : "";
            }
        }

        try (InputStream in = new FileInputStream(file)) {
            return readAll(in);
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> parseCookies(String text) {
        Map<String, String> cookies = new LinkedHashMap<>();
        if (text == null) {
            return cookies;
        }

        for (String rawLine : text.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.startsWith("#HttpOnly_")) {
                line = line.substring("#HttpOnly_".length());
            } else if (line.startsWith("#")) {
                continue;
            }

            String[] parts = line.split("\\t");
            if (parts.length < 7) {
                parts = line.split("\\s+");
            }
            if (parts.length < 7) {
                continue;
            }

            String domain = parts[0].toLowerCase(Locale.ROOT);
            String cookieName = parts[5].trim();
            String cookieValue = parts[6].trim();

            if (cookieName.isEmpty() || !(domain.endsWith("live.com") || domain.endsWith("xboxlive.com"))) {
                continue;
            }

            cookies.put(cookieName, cookieValue);
        }

        return cookies;
    }

    private static String cookieHeader(Map<String, String> cookies) {
        return cookies.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("; "));
    }

    private static String follow(String start, Map<String, String> cookies) {
        String current = start;

        for (int i = 0; i < 10; i++) {
            HttpsURLConnection connection = null;
            try {
                connection = (HttpsURLConnection) new URL(current).openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("User-Agent", USER_AGENT);
                connection.setRequestProperty("Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
                connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
                connection.setRequestProperty("Cookie", cookieHeader(cookies));

                int code = connection.getResponseCode();
                mergeSetCookies(connection.getHeaderFields(), cookies);

                if (code >= 300 && code < 400) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) {
                        return null;
                    }
                    if (location.contains("oauth20_desktop.srf")
                            || location.contains("access_token=")
                            || location.contains("error=")) {
                        return location;
                    }
                    current = new URL(new URL(current), location).toString();
                    continue;
                }

                return null;
            } catch (Exception e) {
                return null;
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }

        return null;
    }

    private static void mergeSetCookies(Map<String, List<String>> headers, Map<String, String> cookies) {
        if (headers == null) {
            return;
        }
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if (entry.getKey() == null || !entry.getKey().equalsIgnoreCase("Set-Cookie")) {
                continue;
            }
            for (String header : entry.getValue()) {
                if (header == null) {
                    continue;
                }
                String pair = header.split(";", 2)[0];
                int equals = pair.indexOf('=');
                if (equals <= 0) {
                    continue;
                }
                String cookieName = pair.substring(0, equals).trim();
                String cookieValue = pair.substring(equals + 1).trim();
                if (cookieName.isEmpty()) {
                    continue;
                }
                if (cookieValue.isEmpty() || cookieValue.equalsIgnoreCase("deleted")) {
                    cookies.remove(cookieName);
                } else {
                    cookies.put(cookieName, cookieValue);
                }
            }
        }
    }

    private static Map<String, String> parseLocation(String location) {
        Map<String, String> params = new HashMap<>();
        if (location == null) {
            return params;
        }

        String data = location;
        int hash = data.indexOf('#');
        int query = data.indexOf('?');
        if (hash >= 0) {
            data = data.substring(hash + 1);
        } else if (query >= 0) {
            data = data.substring(query + 1);
        } else {
            return params;
        }

        for (String pair : data.split("&")) {
            int equals = pair.indexOf('=');
            if (equals <= 0) {
                continue;
            }
            String key = decode(pair.substring(0, equals));
            String value = decode(pair.substring(equals + 1));
            params.put(key, value);
        }

        return params;
    }

    private static boolean isInteractionError(Map<String, String> params) {
        String error = params.get("error");
        if (error == null) {
            return false;
        }
        return error.equals("interaction_required")
                || error.equals("login_required")
                || error.equals("consent_required");
    }
}