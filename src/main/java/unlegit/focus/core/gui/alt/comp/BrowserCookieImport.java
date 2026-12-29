package unlegit.focus.core.gui.alt.comp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class BrowserCookieImport {

    private static final String COOKIE_HOST = "login.live.com";
    private static final String COOKIE_HOST_URL = "https://" + COOKIE_HOST + "/robots.txt";

    private BrowserCookieImport() {
    }

    public static String openInIncognito(List<NetscapeCookie> cookies, String url) {
        if (cookies == null || cookies.isEmpty()) return "No cookies to import";

        File browser = findBrowser();
        if (browser == null) return "No supported browser found";

        if (isGecko(browser)) return importGecko(browser, cookies, url);
        if (isChromium(browser)) return importChromium(browser, cookies, url);
        return "Unsupported browser: " + browser.getName();
    }

    private static String importChromium(File browser, List<NetscapeCookie> cookies, String url) {
        File profile = newProfile();
        if (profile == null) return "Could not create a temporary browser profile";

        Process process;
        try {
            List<String> command = new ArrayList<>();
            command.add(browser.getAbsolutePath());
            command.add("--user-data-dir=" + profile.getAbsolutePath());
            command.add("--incognito");
            command.add("--remote-debugging-port=0");
            command.add("--no-first-run");
            command.add("--no-default-browser-check");
            command.add("--disable-sync");
            command.add("--disable-extensions");
            command.add("--disable-features=msEdgeFirstRunExperience");
            command.add("about:blank");
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            return "Could not start " + browser.getName();
        }

        int port = debugPort(process, profile);
        if (port <= 0) {
            process.destroy();
            return "Browser did not open a debugging port";
        }

        String socket = pageSocket(port);
        if (socket == null) {
            process.destroy();
            return "Browser did not expose a page to load cookies into";
        }

        DevTools devtools = null;
        try {
            devtools = new DevTools();
            devtools.connect(port, socket);

            int accepted = 0;
            for (NetscapeCookie cookie : cookies) {
                if (devtools.command("Network.setCookie", chromiumCookie(cookie)) != null) accepted++;
            }
            if (accepted == 0) return "Browser rejected the cookies";

            JsonObject navigate = new JsonObject();
            navigate.addProperty("url", url);
            devtools.command("Page.navigate", navigate);
            return null;
        } catch (Exception e) {
            return "Cookie import failed";
        } finally {
            if (devtools != null) devtools.close();
        }
    }

    private static String importGecko(File browser, List<NetscapeCookie> cookies, String url) {
        File profile = newProfile();
        if (profile == null) return "Could not create a temporary browser profile";

        int port = freePort();
        if (port <= 0) return "Could not reserve a browser port";
        if (!writePreferences(profile, port)) return "Could not write the temporary browser profile";

        Process process;
        try {
            List<String> command = new ArrayList<>();
            command.add(browser.getAbsolutePath());
            command.add("-private");
            command.add("-no-remote");
            command.add("--marionette");
            command.add("-profile");
            command.add(profile.getAbsolutePath());
            command.add("about:blank");
            process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            return "Could not start " + browser.getName();
        }

        Socket socket = connect(port, 30000L);
        if (socket == null) {
            process.destroy();
            return "Browser did not start";
        }

        Marionette marionette;
        try {
            marionette = new Marionette(socket);
        } catch (IOException e) {
            return "Cookie import failed";
        }

        try {
            if (marionette.greeting() == null) return "Browser refused the connection";

            JsonObject capabilities = new JsonObject();
            capabilities.add("capabilities", new JsonObject());
            if (marionette.command("WebDriver:NewSession", capabilities) == null) {
                return "Browser refused the session";
            }

            JsonObject navigate = new JsonObject();
            navigate.addProperty("url", COOKIE_HOST_URL);
            if (marionette.command("WebDriver:Navigate", navigate) == null) {
                return "Could not open " + COOKIE_HOST;
            }

            int accepted = 0;
            for (NetscapeCookie cookie : cookies) {
                JsonObject params = new JsonObject();
                params.add("cookie", geckoCookie(cookie));
                if (marionette.command("WebDriver:AddCookie", params) != null) accepted++;
            }
            if (accepted == 0) return "Browser rejected the cookies";

            JsonObject target = new JsonObject();
            target.addProperty("url", url);
            marionette.command("WebDriver:Navigate", target);
            return null;
        } catch (IOException e) {
            return "Cookie import failed";
        } finally {
            marionette.close();
        }
    }

    private static JsonObject chromiumCookie(NetscapeCookie cookie) {
        JsonObject params = new JsonObject();
        params.addProperty("name", cookie.name);
        params.addProperty("value", cookie.value);

        String host = cookie.domain.startsWith(".") ? cookie.domain.substring(1) : cookie.domain;
        if (cookie.name.startsWith("__Host-")) {
            params.addProperty("url", "https://" + host + "/");
            params.addProperty("secure", true);
        } else {
            params.addProperty("domain", cookie.domain);
            params.addProperty("path", cookie.path);
            params.addProperty("secure", cookie.secure);
        }

        params.addProperty("httpOnly", cookie.httpOnly);
        params.addProperty("expires", cookie.expires > 0 ? cookie.expires : -1);
        return params;
    }

    private static JsonObject geckoCookie(NetscapeCookie cookie) {
        JsonObject json = new JsonObject();
        json.addProperty("name", cookie.name);
        json.addProperty("value", cookie.value);
        json.addProperty("path", cookie.path);
        json.addProperty("domain", cookie.domain);
        json.addProperty("secure", cookie.secure);
        json.addProperty("httpOnly", cookie.httpOnly);
        if (cookie.expires > 0) json.addProperty("expiry", cookie.expires);
        return json;
    }

    private static File newProfile() {
        File profile = new File(System.getProperty("java.io.tmpdir"),
                "focus-cookie-" + Long.toHexString(System.nanoTime()));
        return profile.mkdirs() ? profile : null;
    }

    private static boolean writePreferences(File profile, int port) {
        String preferences = "user_pref(\"marionette.port\", " + port + ");\n"
                + "user_pref(\"browser.shell.checkDefaultBrowser\", false);\n"
                + "user_pref(\"browser.aboutwelcome.enabled\", false);\n"
                + "user_pref(\"browser.startup.page\", 0);\n"
                + "user_pref(\"datareporting.policy.dataSubmissionEnabled\", false);\n"
                + "user_pref(\"toolkit.telemetry.enabled\", false);\n";

        try (OutputStream out = new FileOutputStream(new File(profile, "user.js"))) {
            out.write(preferences.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        } catch (IOException e) {
            return -1;
        }
    }

    private static Socket connect(int port, long timeout) {
        long deadline = System.currentTimeMillis() + timeout;

        while (System.currentTimeMillis() < deadline) {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress("127.0.0.1", port), 1000);
                socket.setSoTimeout(60000);
                return socket;
            } catch (IOException e) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
            sleep(200);
        }

        return null;
    }

    private static int debugPort(Process process, File profile) {
        File portFile = new File(profile, "DevToolsActivePort");
        long deadline = System.currentTimeMillis() + 20000L;

        while (System.currentTimeMillis() < deadline) {
            if (portFile.isFile()) {
                try {
                    List<String> lines = readLines(portFile);
                    if (!lines.isEmpty()) return Integer.parseInt(lines.get(0).trim());
                } catch (Exception ignored) {
                }
            }
            if (!process.isAlive()) return -1;
            sleep(100);
        }

        return -1;
    }

    private static String pageSocket(int port) {
        long deadline = System.currentTimeMillis() + 10000L;
        boolean created = false;

        while (System.currentTimeMillis() < deadline) {
            try {
                String socket = socketFrom(httpGet("http://127.0.0.1:" + port + "/json/list"));
                if (socket != null) return socket;
                if (!created) {
                    created = true;
                    httpGet("http://127.0.0.1:" + port + "/json/new?about:blank", true);
                }
            } catch (Exception ignored) {
            }
            sleep(150);
        }

        return null;
    }

    private static String socketFrom(String body) {
        try {
            JsonArray targets = JsonParser.parseString(body).getAsJsonArray();
            for (JsonElement element : targets) {
                if (!element.isJsonObject()) continue;
                JsonObject target = element.getAsJsonObject();
                JsonElement type = target.get("type");
                JsonElement socket = target.get("webSocketDebuggerUrl");
                if (type != null && socket != null && "page".equals(type.getAsString())) {
                    return socket.getAsString();
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String httpGet(String address) throws IOException {
        return httpGet(address, false);
    }

    private static String httpGet(String address, boolean put) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod(put ? "PUT" : "GET");
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            connection.disconnect();
        }
    }

    private static List<String> readLines(File file) throws IOException {
        List<String> lines = new ArrayList<>();
        try (InputStream in = new java.io.FileInputStream(file)) {
            ByteArrayOutputStream current = new ByteArrayOutputStream();
            int read;
            while ((read = in.read()) != -1) {
                if (read == '\n') {
                    lines.add(new String(current.toByteArray(), StandardCharsets.UTF_8).trim());
                    current.reset();
                } else if (read != '\r') {
                    current.write(read);
                }
            }
            if (current.size() > 0) {
                lines.add(new String(current.toByteArray(), StandardCharsets.UTF_8).trim());
            }
        }
        return lines;
    }

    private static void sleep(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static File findBrowser() {
        File preferred = defaultBrowser();
        if (preferred != null && (isGecko(preferred) || isChromium(preferred))) return preferred;

        for (String[] entry : candidates()) {
            File file = resolve(entry[1]);
            if (file != null) return file;
        }

        return null;
    }

    private static List<String[]> candidates() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        List<String[]> entries = new ArrayList<>();

        if (os.contains("win")) {
            String programFiles = System.getenv("ProgramFiles");
            String programFilesX86 = System.getenv("ProgramFiles(x86)");
            String localAppData = System.getenv("LOCALAPPDATA");

            add(entries, programFiles, "Google\\Chrome\\Application\\chrome.exe");
            add(entries, programFilesX86, "Google\\Chrome\\Application\\chrome.exe");
            add(entries, localAppData, "Google\\Chrome\\Application\\chrome.exe");
            add(entries, programFilesX86, "Microsoft\\Edge\\Application\\msedge.exe");
            add(entries, programFiles, "Microsoft\\Edge\\Application\\msedge.exe");
            add(entries, localAppData, "Microsoft\\Edge\\Application\\msedge.exe");
            add(entries, programFiles, "BraveSoftware\\Brave-Browser\\Application\\brave.exe");
            add(entries, programFilesX86, "BraveSoftware\\Brave-Browser\\Application\\brave.exe");
            add(entries, localAppData, "BraveSoftware\\Brave-Browser\\Application\\brave.exe");
            add(entries, programFiles, "Waterfox\\waterfox.exe");
            add(entries, programFilesX86, "Waterfox\\waterfox.exe");
            add(entries, programFiles, "Mozilla Firefox\\firefox.exe");
            add(entries, programFilesX86, "Mozilla Firefox\\firefox.exe");
            add(entries, localAppData, "Vivaldi\\Application\\vivaldi.exe");
            add(entries, programFiles, "Vivaldi\\Application\\vivaldi.exe");
            add(entries, localAppData, "Programs\\Opera\\opera.exe");
            add(entries, programFiles, "Opera\\opera.exe");
        } else if (os.contains("mac")) {
            add(entries, "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
            add(entries, "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge");
            add(entries, "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser");
            add(entries, "/Applications/Chromium.app/Contents/MacOS/Chromium");
            add(entries, "/Applications/Waterfox.app/Contents/MacOS/waterfox");
            add(entries, "/Applications/Firefox.app/Contents/MacOS/firefox");
            add(entries, "/Applications/Vivaldi.app/Contents/MacOS/Vivaldi");
        } else {
            add(entries, "google-chrome");
            add(entries, "google-chrome-stable");
            add(entries, "chromium");
            add(entries, "chromium-browser");
            add(entries, "microsoft-edge");
            add(entries, "microsoft-edge-stable");
            add(entries, "brave-browser");
            add(entries, "firefox");
            add(entries, "waterfox");
            add(entries, "librewolf");
            add(entries, "vivaldi-stable");
        }

        return entries;
    }

    private static File defaultBrowser() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

        if (os.contains("win")) {
            String progId = regValue("HKCU\\Software\\Microsoft\\Windows\\Shell\\Associations"
                    + "\\UrlAssociations\\https\\UserChoice", "ProgId");
            if (progId.isEmpty()) {
                progId = regValue("HKLM\\Software\\Microsoft\\Windows\\Shell\\Associations"
                        + "\\UrlAssociations\\https\\UserChoice", "ProgId");
            }
            if (progId.isEmpty()) return null;

            String command = regValue("HKCU\\Software\\Classes\\" + progId + "\\shell\\open\\command", null);
            if (command.isEmpty()) {
                command = regValue("HKLM\\Software\\Classes\\" + progId + "\\shell\\open\\command", null);
            }
            return executable(command);
        }

        if (os.contains("mac")) return null;

        String desktop = exec("xdg-settings", "get", "default-web-browser").trim();
        if (desktop.isEmpty()) desktop = exec("xdg-mime", "query", "default", "x-scheme-handler/https").trim();
        if (desktop.isEmpty()) return null;

        String name = desktop;
        if (name.endsWith(".desktop")) name = name.substring(0, name.length() - ".desktop".length());
        int dot = name.lastIndexOf('.');
        if (dot >= 0) name = name.substring(dot + 1);
        return resolve(name);
    }

    private static String regValue(String key, String name) {
        List<String> command = new ArrayList<>();
        command.add("reg");
        command.add("query");
        command.add(key);
        if (name == null) {
            command.add("/ve");
        } else {
            command.add("/v");
            command.add(name);
        }

        for (String line : exec(command.toArray(new String[0])).split("\\r?\\n")) {
            int index = line.indexOf("REG_SZ");
            if (index < 0) continue;
            return line.substring(index + "REG_SZ".length()).trim();
        }
        return "";
    }

    private static String exec(String... command) {
        try {
            Process process = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();
            byte[] output = process.getInputStream().readAllBytes();
            process.waitFor(3, TimeUnit.SECONDS);
            return new String(output, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private static File executable(String command) {
        String value = command.trim();
        if (value.isEmpty()) return null;

        if (value.startsWith("\"")) {
            int end = value.indexOf('"', 1);
            if (end <= 1) return null;
            value = value.substring(1, end);
        } else {
            int space = value.indexOf(' ');
            if (space > 0) value = value.substring(0, space);
        }

        File file = new File(value);
        return file.isFile() ? file : null;
    }

    private static boolean isGecko(File browser) {
        String name = browser.getName().toLowerCase(Locale.ROOT).replace(".exe", "");
        return name.equals("firefox") || name.equals("waterfox") || name.equals("librewolf")
                || name.equals("floorp") || name.equals("zen") || name.equals("basilisk");
    }

    private static boolean isChromium(File browser) {
        String name = browser.getName().toLowerCase(Locale.ROOT);
        return name.contains("chrome") || name.contains("chromium") || name.contains("msedge")
                || name.contains("brave") || name.contains("opera") || name.contains("vivaldi")
                || name.contains("thorium") || name.contains("yandex");
    }

    private static void add(List<String[]> entries, String directory, String name) {
        if (directory == null || directory.isEmpty()) return;
        entries.add(new String[]{directory + File.separator + name});
    }

    private static void add(List<String[]> entries, String name) {
        entries.add(new String[]{name});
    }

    private static File resolve(String path) {
        if (path.indexOf(File.separatorChar) >= 0 || path.indexOf('/') >= 0) {
            File file = new File(path);
            return file.isFile() ? file : null;
        }

        String searchPath = System.getenv("PATH");
        if (searchPath == null) return null;
        for (String directory : searchPath.split(File.pathSeparator)) {
            if (directory.isEmpty()) continue;
            File file = new File(directory, path);
            if (file.isFile() && file.canExecute()) return file;
        }
        return null;
    }

    private static final class Marionette {

        private final Socket socket;
        private final InputStream in;
        private final OutputStream out;
        private int nextId = 0;

        Marionette(Socket socket) throws IOException {
            this.socket = socket;
            this.in = socket.getInputStream();
            this.out = socket.getOutputStream();
        }

        JsonObject greeting() throws IOException {
            JsonElement message = read();
            if (message == null || !message.isJsonObject()) return null;

            JsonObject greeting = message.getAsJsonObject();
            JsonElement application = greeting.get("applicationType");
            if (application == null || !"gecko".equals(application.getAsString())) return null;
            return greeting;
        }

        JsonElement command(String name, JsonObject params) throws IOException {
            int id = ++nextId;
            JsonArray message = new JsonArray();
            message.add(0);
            message.add(id);
            message.add(name);
            message.add(params != null ? params : new JsonObject());
            write(message.toString());

            JsonElement response = read();
            if (response == null || !response.isJsonArray()) return null;

            JsonArray result = response.getAsJsonArray();
            if (result.size() < 4) return null;
            JsonElement error = result.get(2);
            if (error != null && !error.isJsonNull()) return null;
            return result.get(3);
        }

        void close() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }

        private void write(String message) throws IOException {
            byte[] payload = message.getBytes(StandardCharsets.UTF_8);
            out.write((payload.length + ":").getBytes(StandardCharsets.UTF_8));
            out.write(payload);
            out.flush();
        }

        private JsonElement read() throws IOException {
            StringBuilder header = new StringBuilder();
            while (true) {
                int read = in.read();
                if (read < 0) return null;
                if (read == ':') break;
                header.append((char) read);
            }

            int length;
            try {
                length = Integer.parseInt(header.toString().trim());
            } catch (NumberFormatException e) {
                return null;
            }

            byte[] payload = new byte[length];
            int offset = 0;
            while (offset < length) {
                int read = in.read(payload, offset, length - offset);
                if (read < 0) return null;
                offset += read;
            }

            try {
                return JsonParser.parseString(new String(payload, StandardCharsets.UTF_8));
            } catch (Exception e) {
                return null;
            }
        }
    }

    private static final class DevTools {

        private final Socket socket = new Socket();
        private final SecureRandom random = new SecureRandom();
        private InputStream in;
        private OutputStream out;
        private int nextId = 0;

        void connect(int port, String address) throws IOException {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 5000);
            socket.setSoTimeout(15000);
            in = socket.getInputStream();
            out = socket.getOutputStream();

            String path = address;
            int scheme = address.indexOf("://");
            if (scheme >= 0) path = address.substring(scheme + 3);
            int slash = path.indexOf('/');
            path = slash >= 0 ? path.substring(slash) : "/";

            byte[] nonce = new byte[16];
            random.nextBytes(nonce);

            String request = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: 127.0.0.1:" + port + "\r\n"
                    + "Upgrade: websocket\r\n"
                    + "Connection: Upgrade\r\n"
                    + "Sec-WebSocket-Key: " + Base64.getEncoder().encodeToString(nonce) + "\r\n"
                    + "Sec-WebSocket-Version: 13\r\n\r\n";
            out.write(request.getBytes(StandardCharsets.US_ASCII));
            out.flush();

            String status = readLine();
            if (status == null || !status.contains("101")) throw new IOException("Upgrade refused");
            String header;
            while ((header = readLine()) != null && !header.isEmpty()) {
            }
        }

        JsonObject command(String method, JsonObject params) throws IOException {
            int id = ++nextId;
            JsonObject message = new JsonObject();
            message.addProperty("id", id);
            message.addProperty("method", method);
            if (params != null) message.add("params", params);
            writeFrame(0x1, message.toString().getBytes(StandardCharsets.UTF_8));

            String expected = "\"id\":" + id;
            long deadline = System.currentTimeMillis() + 15000L;
            while (System.currentTimeMillis() < deadline) {
                String text = readText();
                if (text == null) return null;
                if (!text.replace(" ", "").contains(expected)) continue;
                try {
                    JsonElement element = JsonParser.parseString(text);
                    if (!element.isJsonObject()) return null;
                    JsonObject result = element.getAsJsonObject();
                    return result.get("result") != null && result.get("result").isJsonObject()
                            ? result.getAsJsonObject("result") : result;
                } catch (Exception e) {
                    return null;
                }
            }
            return null;
        }

        void close() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }

        private void writeFrame(int opcode, byte[] payload) throws IOException {
            ByteArrayOutputStream frame = new ByteArrayOutputStream();
            frame.write(0x80 | opcode);

            int length = payload.length;
            if (length < 126) {
                frame.write(0x80 | length);
            } else if (length <= 0xFFFF) {
                frame.write(0x80 | 126);
                frame.write((length >> 8) & 0xFF);
                frame.write(length & 0xFF);
            } else {
                frame.write(0x80 | 127);
                for (int shift = 56; shift >= 0; shift -= 8) {
                    frame.write((int) (((long) length >> shift) & 0xFF));
                }
            }

            byte[] mask = new byte[4];
            random.nextBytes(mask);
            frame.write(mask, 0, 4);
            for (int i = 0; i < length; i++) {
                frame.write(payload[i] ^ mask[i & 3]);
            }

            out.write(frame.toByteArray());
            out.flush();
        }

        private String readText() throws IOException {
            ByteArrayOutputStream message = new ByteArrayOutputStream();

            while (true) {
                int first = in.read();
                if (first < 0) return null;
                int second = in.read();
                if (second < 0) return null;

                boolean fin = (first & 0x80) != 0;
                int opcode = first & 0x0F;
                boolean masked = (second & 0x80) != 0;
                long length = second & 0x7F;

                if (length == 126) {
                    length = ((long) readByte() << 8) | readByte();
                } else if (length == 127) {
                    length = 0;
                    for (int i = 0; i < 8; i++) {
                        length = (length << 8) | readByte();
                    }
                }

                byte[] mask = new byte[4];
                if (masked) readFully(mask);

                byte[] payload = new byte[(int) length];
                readFully(payload);
                if (masked) {
                    for (int i = 0; i < payload.length; i++) {
                        payload[i] ^= mask[i & 3];
                    }
                }

                if (opcode == 0x8) return null;
                if (opcode == 0x9) {
                    writeFrame(0xA, payload);
                    continue;
                }
                if (opcode == 0x0 || opcode == 0x1 || opcode == 0x2) {
                    message.write(payload);
                    if (fin) return new String(message.toByteArray(), StandardCharsets.UTF_8);
                }
            }
        }

        private String readLine() throws IOException {
            ByteArrayOutputStream line = new ByteArrayOutputStream();
            while (true) {
                int read = in.read();
                if (read < 0) return line.size() > 0
                        ? new String(line.toByteArray(), StandardCharsets.US_ASCII) : null;
                if (read == '\n') break;
                if (read != '\r') line.write(read);
            }
            return new String(line.toByteArray(), StandardCharsets.US_ASCII);
        }

        private int readByte() throws IOException {
            int read = in.read();
            if (read < 0) throw new IOException("Connection closed");
            return read;
        }

        private void readFully(byte[] target) throws IOException {
            int offset = 0;
            while (offset < target.length) {
                int read = in.read(target, offset, target.length - offset);
                if (read < 0) throw new IOException("Connection closed");
                offset += read;
            }
        }
    }
}
