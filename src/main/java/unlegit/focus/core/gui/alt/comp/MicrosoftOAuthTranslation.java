package unlegit.focus.core.gui.alt.comp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import unlegit.focus.utilities.impl.client.NetworkUtils;

import java.awt.*;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

// this class started way back in Monsoon Reborn in 2024, have been improving it since then.
public class MicrosoftOAuthTranslation {

    public static boolean isRefreshToken(String token) {
        return token != null && token.startsWith("M.C");
    }

    public static class LoginData {
        public String mcToken;
        public String newRefreshToken;
        public String uuid, username;

        public LoginData() {
        }

        public LoginData(String mcToken, String newRefreshToken, String uuid, String username) {
            this.mcToken = mcToken;
            this.newRefreshToken = newRefreshToken;
            this.uuid = uuid;
            this.username = username;
        }

        public boolean isGood() {
            return mcToken != null;
        }
    }

    private static class RedeemResult {
        AuthTokenResponse response;
        String rpsPrefix;
    }

    private static final String CLIENT_ID = "9fbc7315-7200-4b2b-a655-bb38c865da17";
    private static final String CLIENT_SECRET = "Bzn8Q~YryydJsydgnnxHgJq.NM3Oo4.AEEohLbBb";
    private static final String XBOX_CLIENT_ID = "00000000402b5328";
    private static final String XBOX_REDIRECT_URI = "https://login.live.com/oauth20_desktop.srf";
    private static final String XBOX_SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
    private static final int PORT = 8247;

    private static final List<ServerSocket> listeners = new ArrayList<>();
    private static Consumer<String> callback;

    static boolean browse(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop desktop = Desktop.getDesktop();
                if (desktop.isSupported(Desktop.Action.BROWSE)) {
                    desktop.browse(new URI(url));
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }

        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        List<String[]> launchers = new ArrayList<>();

        if (os.contains("win")) {
            launchers.add(new String[]{"rundll32", "url.dll,FileProtocolHandler", url});
            launchers.add(new String[]{"cmd", "/c", "start", "", url});
        } else if (os.contains("mac")) {
            launchers.add(new String[]{"open", url});
        } else {
            launchers.add(new String[]{"xdg-open", url});
            launchers.add(new String[]{"sensible-browser", url});
            launchers.add(new String[]{"gnome-open", url});
            launchers.add(new String[]{"kde-open", url});
        }

        for (String[] launcher : launchers) {
            try {
                new ProcessBuilder(launcher).start();
                return true;
            } catch (IOException ignored) {
            }
        }

        return false;
    }

    public static String browserLoginUrl() {
        return "https://login.live.com/oauth20_authorize.srf?client_id=" + CLIENT_ID
                + "&client_secret=" + CLIENT_SECRET
                + "&response_type=code&redirect_uri=http://localhost:" + PORT
                + "&scope=XboxLive.signin%20offline_access";
    }

    public static void awaitBrowserCallback(Consumer<String> callback) {
        MicrosoftOAuthTranslation.callback = callback;

        if (!startServer() && callback != null) {
            callback.accept(null);
        }
    }

    public static void getRefreshToken(Consumer<String> callback) {
        awaitBrowserCallback(callback);

        if (!browse(browserLoginUrl()) && callback != null) {
            callback.accept(null);
        }
    }

    private static JsonObject parseObject(String json) {
        if (json == null || json.isEmpty()) return null;
        try {
            JsonElement element = JsonParser.parseString(json);
            return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String string(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : null;
    }

    private static JsonObject object(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static JsonArray array(JsonObject obj, String key) {
        JsonElement element = obj.get(key);
        return element != null && element.isJsonArray() ? element.getAsJsonArray() : null;
    }

    private static AuthTokenResponse parseAuthToken(String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        AuthTokenResponse res = new AuthTokenResponse();
        res.access_token = string(obj, "access_token");
        res.refresh_token = string(obj, "refresh_token");
        return res;
    }

    private static XblXstsResponse parseXblXsts(String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        XblXstsResponse res = new XblXstsResponse();
        res.Token = string(obj, "Token");
        JsonObject claims = object(obj, "DisplayClaims");
        if (claims != null) {
            XblXstsResponse.DisplayClaims dc = new XblXstsResponse.DisplayClaims();
            JsonArray xui = array(claims, "xui");
            if (xui != null) {
                XblXstsResponse.DisplayClaims.Claim[] arr = new XblXstsResponse.DisplayClaims.Claim[xui.size()];
                for (int i = 0; i < xui.size(); i++) {
                    JsonElement element = xui.get(i);
                    if (element != null && element.isJsonObject()) {
                        arr[i] = new XblXstsResponse.DisplayClaims.Claim();
                        arr[i].uhs = string(element.getAsJsonObject(), "uhs");
                    }
                }
                dc.xui = arr;
            }
            res.DisplayClaims = dc;
        }
        return res;
    }

    private static McResponse parseMc(String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        McResponse res = new McResponse();
        res.access_token = string(obj, "access_token");
        return res;
    }

    private static GameOwnershipResponse parseOwnership(String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        GameOwnershipResponse res = new GameOwnershipResponse();
        JsonArray items = array(obj, "items");
        if (items != null) {
            GameOwnershipResponse.Item[] arr = new GameOwnershipResponse.Item[items.size()];
            for (int i = 0; i < items.size(); i++) {
                JsonElement element = items.get(i);
                if (element != null && element.isJsonObject()) {
                    arr[i] = new GameOwnershipResponse.Item();
                    arr[i].name = string(element.getAsJsonObject(), "name");
                }
            }
            res.items = arr;
        }
        return res;
    }

    private static ProfileResponse parseProfile(String json) {
        JsonObject obj = parseObject(json);
        if (obj == null) return null;
        ProfileResponse res = new ProfileResponse();
        res.id = string(obj, "id");
        res.name = string(obj, "name");
        return res;
    }

    public static LoginData login(String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) return new LoginData();

        RedeemResult redeemed = redeemRefreshToken(refreshToken);
        if (redeemed == null || redeemed.response == null || redeemed.response.access_token == null
                || redeemed.response.access_token.isEmpty()) return new LoginData();

        String accessToken = redeemed.response.access_token;
        String newRefreshToken = redeemed.response.refresh_token != null ? redeemed.response.refresh_token : refreshToken;

        XblXstsResponse xblRes = parseXblXsts(
                NetworkUtils.postExternal("https://user.auth.xboxlive.com/user/authenticate",
                        "{\"Properties\":{\"AuthMethod\":\"RPS\",\"SiteName\":\"user.auth.xboxlive.com\",\"RpsTicket\":\""
                                + redeemed.rpsPrefix + accessToken + "\"},\"RelyingParty\":\"http://auth.xboxlive.com\",\"TokenType\":\"JWT\"}", true));

        if (xblRes == null || xblRes.Token == null || xblRes.Token.isEmpty()) return new LoginData();

        XblXstsResponse xstsRes = parseXblXsts(
                NetworkUtils.postExternal("https://xsts.auth.xboxlive.com/xsts/authorize",
                        "{\"Properties\":{\"SandboxId\":\"RETAIL\",\"UserTokens\":[\"" + xblRes.Token
                                + "\"]},\"RelyingParty\":\"rp://api.minecraftservices.com/\",\"TokenType\":\"JWT\"}", true));

        if (xstsRes == null || xstsRes.Token == null || xstsRes.Token.isEmpty()) return new LoginData();
        if (xblRes.DisplayClaims == null || xblRes.DisplayClaims.xui == null || xblRes.DisplayClaims.xui.length == 0
                || xblRes.DisplayClaims.xui[0].uhs == null || xblRes.DisplayClaims.xui[0].uhs.isEmpty())
            return new LoginData();

        McResponse mcRes = parseMc(
                NetworkUtils.postExternal("https://api.minecraftservices.com/authentication/login_with_xbox",
                        "{\"identityToken\":\"XBL3.0 x=" + xblRes.DisplayClaims.xui[0].uhs + ";" + xstsRes.Token + "\"}", true));

        if (mcRes == null || mcRes.access_token == null || mcRes.access_token.isEmpty()) return new LoginData();

        GameOwnershipResponse gameOwnershipRes = parseOwnership(
                NetworkUtils.getBearerResponse("https://api.minecraftservices.com/entitlements/mcstore", mcRes.access_token));

        if (gameOwnershipRes == null || !gameOwnershipRes.hasGameOwnership()) return new LoginData();

        ProfileResponse profileRes = parseProfile(
                NetworkUtils.getBearerResponse("https://api.minecraftservices.com/minecraft/profile", mcRes.access_token));

        if (profileRes == null || profileRes.id == null || profileRes.id.isEmpty()
                || profileRes.name == null || profileRes.name.isEmpty()) return new LoginData();

        return new LoginData(mcRes.access_token, newRefreshToken, profileRes.id, profileRes.name);
    }

    private static RedeemResult redeemRefreshToken(String refreshToken) {
        AuthTokenResponse res = parseAuthToken(
                NetworkUtils.postExternal("https://login.live.com/oauth20_token.srf",
                        "client_id=" + XBOX_CLIENT_ID + "&grant_type=refresh_token&redirect_uri=" + XBOX_REDIRECT_URI
                                + "&refresh_token=" + refreshToken + "&scope=" + XBOX_SCOPE, false));

        if (res != null && res.access_token != null && !res.access_token.isEmpty()) {
            RedeemResult result = new RedeemResult();
            result.response = res;
            result.rpsPrefix = "t=";
            return result;
        }

        AuthTokenResponse fallback = parseAuthToken(
                NetworkUtils.postExternal("https://login.live.com/oauth20_token.srf",
                        "client_id=" + CLIENT_ID + "&client_secret=" + CLIENT_SECRET + "&refresh_token=" + refreshToken
                                + "&grant_type=refresh_token&redirect_uri=http://localhost:" + PORT, false));

        RedeemResult result = new RedeemResult();
        result.response = fallback;
        result.rpsPrefix = "d=";
        return result;
    }

    private static boolean startServer() {
        synchronized (listeners) {
            if (!listeners.isEmpty()) {
                return true;
            }
        }

        List<ServerSocket> bound = new ArrayList<>();
        ServerSocket v4 = listen("127.0.0.1");

        if (v4 != null) {
            bound.add(v4);
        }

        ServerSocket v6 = listen("::1");

        if (v6 != null) {
            bound.add(v6);
        }

        if (bound.isEmpty()) {
            return false;
        }

        synchronized (listeners) {
            listeners.addAll(bound);
        }

        for (ServerSocket socket : bound) {
            Thread thread = new Thread(() -> serve(socket), "MS-OAuth-Callback");
            thread.setDaemon(true);
            thread.start();
        }

        return true;
    }

    private static ServerSocket listen(String address) {
        ServerSocket socket = null;

        try {
            socket = new ServerSocket();
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(InetAddress.getByName(address), PORT));
            return socket;
        } catch (IOException e) {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }

            return null;
        }
    }

    private static void stopServer() {
        List<ServerSocket> closing;

        synchronized (listeners) {
            closing = new ArrayList<>(listeners);
            listeners.clear();
        }

        for (ServerSocket socket : closing) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static void serve(ServerSocket listening) {
        while (!listening.isClosed()) {
            Socket client;

            try {
                client = listening.accept();
            } catch (IOException e) {
                return;
            }

            try (Socket socket = client) {
                if (handle(socket)) {
                    return;
                }
            } catch (IOException ignored) {
            }
        }
    }

    private static boolean handle(Socket socket) throws IOException {
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));

        String requestLine = reader.readLine();

        if (requestLine == null) {
            return false;
        }

        String header;
        while ((header = reader.readLine()) != null && !header.isEmpty()) {
            // consume request headers
        }

        String[] parts = requestLine.split(" ");
        String target = parts.length < 2 ? "" : parts[1];
        Map<String, String> params = parseQuery(target.contains("?") ? target.substring(target.indexOf('?') + 1) : null);
        String code = params.get("code");
        String error = params.get("error");

        if (code == null && error == null) {
            write(socket, "<html><body>Focus login endpoint.</body></html>");
            return false;
        }

        write(socket, code != null
                ? "<html><head><title>Signed in</title></head><body>You may now close this page."
                + "<script>setTimeout(function(){window.close()},1500)</script></body></html>"
                : "<html><head><title>Sign-in cancelled</title></head>"
                + "<body>Microsoft sign-in was cancelled. You may close this page.</body></html>");

        Consumer<String> consumer = callback;
        stopServer();

        if (code == null) {
            if (consumer != null) {
                consumer.accept(null);
            }

            return true;
        }

        Thread exchange = new Thread(() -> exchange(code, consumer), "MS-OAuth-Exchange");
        exchange.setDaemon(true);
        exchange.start();

        return true;
    }

    private static void write(Socket socket, String html) throws IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: text/html; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n";

        OutputStream out = socket.getOutputStream();
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> params = new HashMap<>();

        if (query == null) {
            return params;
        }

        for (String param : query.split("&")) {
            int separator = param.indexOf('=');

            if (separator <= 0) {
                continue;
            }

            params.put(param.substring(0, separator), param.substring(separator + 1));
        }

        return params;
    }

    private static void exchange(String code, Consumer<String> consumer) {
        String refreshToken = null;

        try {
            AuthTokenResponse res = parseAuthToken(
                    NetworkUtils.postExternal("https://login.live.com/oauth20_token.srf",
                            "client_id=" + CLIENT_ID + "&code=" + code + "&client_secret=" + CLIENT_SECRET
                                    + "&grant_type=authorization_code&redirect_uri=http://localhost:" + PORT, false));

            if (res != null) {
                refreshToken = res.refresh_token;
            }
        } catch (Exception ignored) {
        }

        if (consumer != null) {
            consumer.accept(refreshToken);
        }
    }

    private static class AuthTokenResponse {
        public String access_token;
        public String refresh_token;
    }

    private static class XblXstsResponse {
        public String Token;
        public DisplayClaims DisplayClaims;

        private static class DisplayClaims {
            private Claim[] xui;
            private static class Claim {
                private String uhs;
            }
        }
    }

    private static class McResponse {
        public String access_token;
    }

    private static class GameOwnershipResponse {
        private Item[] items;
        private static class Item {
            private String name;
        }
        private boolean hasGameOwnership() {
            if (items == null) return false;
            boolean hasProduct = false, hasGame = false;
            for (Item item : items) {
                if (item == null || item.name == null) continue;
                if (item.name.equals("product_minecraft")) hasProduct = true;
                else if (item.name.equals("game_minecraft")) hasGame = true;
            }
            return hasProduct && hasGame;
        }
    }

    private static class ProfileResponse {
        public String id;
        public String name;
    }
}
