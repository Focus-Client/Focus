package unlegit.focus.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import unlegit.focus.Focus;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Configs hosted in the focuscloud repository. All state is owned by the client thread,
 * the worker threads only do network IO and hand their results back to it.
 */
public final class CloudConfigs {

    private static final String LIST_URL = "https://api.github.com/repos/cooldood-dev/focuscloud/contents";
    private static final String DOWNLOAD_PREFIX = "https://raw.githubusercontent.com/cooldood-dev/focuscloud/";
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9 _()-]{1,48}");
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int TIMEOUT_MS = 8000;
    // GitHub only allows 60 anonymous listings an hour
    private static final long CACHE_MS = 5 * 60 * 1000L;
    private static final long RETRY_MS = 30 * 1000L;

    public enum State {
        LOADING, READY, FAILED
    }

    private static final Map<String, String> entries = new LinkedHashMap<>();
    private static State state = State.READY;
    private static long nextFetch;
    private static String downloading;
    private static String failed;

    private CloudConfigs() {
    }

    public static State state() {
        return state;
    }

    public static List<String> names() {
        return new ArrayList<>(entries.keySet());
    }

    public static boolean isDownloading(String name) {
        return name.equals(downloading);
    }

    public static boolean hasFailed(String name) {
        return name.equals(failed);
    }

    public static void refreshIfStale() {
        if (state != State.LOADING && System.currentTimeMillis() >= nextFetch) {
            refresh();
        }
    }

    public static void refresh() {
        if (state == State.LOADING) {
            return;
        }

        state = State.LOADING;

        run(() -> {
            Map<String, String> found = new LinkedHashMap<>();

            try {
                JsonArray files = new JsonParser().parse(get(LIST_URL)).getAsJsonArray();

                for (JsonElement element : files) {
                    JsonObject file = element.getAsJsonObject();
                    String fileName = file.get("name").getAsString();

                    if (!"file".equals(file.get("type").getAsString())
                            || !fileName.endsWith(ConfigPaths.EXTENSION)) {
                        continue;
                    }

                    String name = fileName.substring(0, fileName.length() - ConfigPaths.EXTENSION.length());
                    String url = file.get("download_url").getAsString();

                    if (SAFE_NAME.matcher(name).matches() && url.startsWith(DOWNLOAD_PREFIX)) {
                        found.put(name, url);
                    }
                }
            } catch (Exception e) {
                sync(() -> {
                    state = State.FAILED;
                    nextFetch = System.currentTimeMillis() + RETRY_MS;
                });
                return;
            }

            sync(() -> {
                entries.clear();
                entries.putAll(found);
                state = State.READY;
                nextFetch = System.currentTimeMillis() + CACHE_MS;
            });
        });
    }

    /**
     * Downloads a cloud config into the config folder and loads it. A different local config with
     * the same name is kept as "name-backup".
     */
    public static void download(String name, Runnable onLoaded) {
        String url = entries.get(name);

        if (url == null || downloading != null) {
            return;
        }

        downloading = name;
        failed = null;

        run(() -> {
            byte[] data = null;

            try {
                data = get(url).getBytes(StandardCharsets.UTF_8);

                JsonElement parsed = new JsonParser().parse(new String(data, StandardCharsets.UTF_8));

                if (!parsed.isJsonObject() || !parsed.getAsJsonObject().has("Modules")) {
                    data = null;
                }
            } catch (Exception e) {
                data = null;
            }

            byte[] result = data;

            sync(() -> {
                downloading = null;

                if (result != null && save(name, result) && new ModuleConfig(name).loadFromFile()) {
                    onLoaded.run();
                    Focus.Logger.chatLog("Loaded cloud config " + name + "!");
                } else {
                    failed = name;
                    Focus.Logger.chatLog("Failed to load cloud config " + name + ".");
                }
            });
        });
    }

    private static boolean save(String name, byte[] data) {
        File directory = ConfigPaths.modules();
        File target = new File(directory, name + ConfigPaths.EXTENSION);

        try {
            Files.createDirectories(directory.toPath());

            if (target.length() > 0 && !Arrays.equals(Files.readAllBytes(target.toPath()), data)) {
                File backup = new File(directory, name + "-backup" + ConfigPaths.EXTENSION);

                Files.copy(target.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            Files.write(target.toPath(), data);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static String get(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(address).toURL().openConnection();

        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("User-Agent", Focus.NAME);

        try {
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + connection.getResponseCode());
            }

            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;

                while ((read = stream.read(buffer)) != -1) {
                    output.write(buffer, 0, read);

                    if (output.size() > MAX_BYTES) {
                        throw new IOException("Response too large");
                    }
                }

                return output.toString(StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static void run(Runnable task) {
        Thread thread = new Thread(task, "Focus Cloud Configs");

        thread.setDaemon(true);
        thread.start();
    }

    private static void sync(Runnable task) {
        Minecraft.getMinecraft().addScheduledTask(task);
    }
}
