package unlegit.focus.utilities.impl.hypixel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public final class HypixelApi {

    public static String API_KEY = "9a3084d5-69d8-47dc-9a9c-4d169f1aa1d8";

    private static final String ENDPOINT = "https://api.hypixel.net/v2/player?uuid=";
    private static final int MAX_CACHE = 512;
    private static final int MAX_QUEUE = 64;
    private static final int WINDOW_LIMIT = 100;
    private static final long WINDOW_MILLIS = 300_000L;
    private static final long SPACING_MILLIS = 200L;
    private static final long BACKOFF_MILLIS = 60_000L;
    private static final int TIMEOUT_MILLIS = 5000;
    private static final int[] SKYWARS_XP = {0, 20, 70, 150, 250, 500, 1000, 2000, 3500, 6000, 10000, 15000};

    private static final Map<UUID, Stats> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<UUID, Stats>(64, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<UUID, Stats> eldest) {
                    return size() > MAX_CACHE;
                }
            });
    private static final BlockingQueue<UUID> QUEUE = new LinkedBlockingQueue<>(MAX_QUEUE);
    private static final long[] STAMPS = new long[WINDOW_LIMIT];
    private static int cursor;

    public static final class Stats {
        public volatile boolean present;
        public int bwLevel;
        public int bwKills;
        public int bwDeaths;
        public int bwFinalKills;
        public int bwFinalDeaths;
        public int bwWins;
        public int bwLosses;
        public int bwWinstreak = -1;
        public int swLevel;
        public int swKills;
        public int swDeaths;
        public int swWins;
        public int swLosses;
        public long loginMillis;
        public boolean special;
    }

    static {
        Thread worker = new Thread(HypixelApi::run, "Focus-HypixelApi");
        worker.setDaemon(true);
        worker.start();
    }

    private HypixelApi() {
    }

    public static void request(UUID id) {
        String key = API_KEY;

        if (key == null || key.isEmpty() || id == null) {
            return;
        }

        Stats stats = new Stats();

        if (CACHE.putIfAbsent(id, stats) == null && !QUEUE.offer(id)) {
            CACHE.remove(id);
        }
    }

    public static Stats get(UUID id) {
        Stats stats = CACHE.get(id);
        return stats != null && stats.present ? stats : null;
    }

    private static void run() {
        while (true) {
            try {
                UUID id = QUEUE.take();
                Stats stats = CACHE.get(id);

                if (stats == null) {
                    continue;
                }

                throttle();

                if (fetch(id, stats) == 429) {
                    Thread.sleep(BACKOFF_MILLIS);
                }

                Thread.sleep(SPACING_MILLIS);
            } catch (InterruptedException exception) {
                return;
            } catch (Exception ignored) {
            }
        }
    }

    private static void throttle() throws InterruptedException {
        long now = System.currentTimeMillis();
        long oldest = STAMPS[cursor];

        if (oldest != 0L && now - oldest < WINDOW_MILLIS) {
            Thread.sleep(WINDOW_MILLIS - (now - oldest));
        }

        STAMPS[cursor] = System.currentTimeMillis();
        cursor = (cursor + 1) % WINDOW_LIMIT;
    }

    private static int fetch(UUID id, Stats stats) {
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection) new URL(ENDPOINT + id).openConnection();
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.setRequestProperty("API-Key", API_KEY);
            connection.setRequestProperty("User-Agent", "Focus");

            int code = connection.getResponseCode();

            if (code != 200) {
                return code;
            }

            try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject root = new JsonParser().parse(reader).getAsJsonObject();
                parse(root, stats);
            }

            return code;
        } catch (Exception exception) {
            return -1;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static void parse(JsonObject root, Stats stats) {
        JsonElement playerElement = root.get("player");

        if (playerElement == null || !playerElement.isJsonObject()) {
            return;
        }

        JsonObject player = playerElement.getAsJsonObject();
        JsonObject all = object(player, "stats");
        JsonObject bedwars = object(all, "Bedwars");
        JsonObject skywars = object(all, "SkyWars");
        JsonObject achievements = object(player, "achievements");

        stats.bwLevel = (int) number(achievements, "bedwars_level");
        stats.bwKills = (int) number(bedwars, "kills_bedwars");
        stats.bwDeaths = (int) number(bedwars, "deaths_bedwars");
        stats.bwFinalKills = (int) number(bedwars, "final_kills_bedwars");
        stats.bwFinalDeaths = (int) number(bedwars, "final_deaths_bedwars");
        stats.bwWins = (int) number(bedwars, "wins_bedwars");
        stats.bwLosses = (int) number(bedwars, "losses_bedwars");
        stats.bwWinstreak = bedwars != null && bedwars.has("winstreak") ? (int) number(bedwars, "winstreak") : -1;

        stats.swKills = (int) number(skywars, "kills");
        stats.swDeaths = (int) number(skywars, "deaths");
        stats.swWins = (int) number(skywars, "wins");
        stats.swLosses = (int) number(skywars, "losses");
        stats.swLevel = skywarsLevel(number(skywars, "skywars_experience"));

        long login = (long) number(player, "lastLogin");
        long logout = (long) number(player, "lastLogout");
        stats.loginMillis = login > 0L && logout < login ? login : 0L;

        String rank = text(player, "rank");
        stats.special = "ADMIN".equals(rank)
                || "MODERATOR".equals(rank)
                || "HELPER".equals(rank)
                || "YOUTUBER".equals(rank)
                || "SUPERSTAR".equals(text(player, "monthlyPackageRank"))
                || "MVP_PLUS".equals(text(player, "newPackageRank"))
                || "MVP_PLUS".equals(text(player, "packageRank"));

        stats.present = true;
    }

    private static int skywarsLevel(double experience) {
        if (experience >= SKYWARS_XP[SKYWARS_XP.length - 1]) {
            return 12 + (int) ((experience - SKYWARS_XP[SKYWARS_XP.length - 1]) / 10000.0D);
        }

        int level = 1;

        for (int i = 0; i < SKYWARS_XP.length; i++) {
            if (experience >= SKYWARS_XP[i]) {
                level = i + 1;
            }
        }

        return level;
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (parent == null) {
            return null;
        }

        JsonElement element = parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    private static double number(JsonObject parent, String key) {
        if (parent == null) {
            return 0.0D;
        }

        JsonElement element = parent.get(key);

        if (element == null || !element.isJsonPrimitive()) {
            return 0.0D;
        }

        try {
            return element.getAsDouble();
        } catch (NumberFormatException exception) {
            return 0.0D;
        }
    }

    private static String text(JsonObject parent, String key) {
        if (parent == null) {
            return "";
        }

        JsonElement element = parent.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }
}