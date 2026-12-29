package unlegit.focus.utilities.impl.media;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LyricsService {

    private static final LyricsService INSTANCE = new LyricsService();

    private static final String API_ROOT = "https://lrclib.net/api";
    private static final String USER_AGENT = "Focus-Media/1.0";
    private static final int TIMEOUT_MILLIS = 6000;
    private static final long PLAIN_LINE_MILLIS = 4000L;
    private static final int MAX_CACHE = 128;
    private static final int MAX_PENDING = 4;

    private static final Pattern TIME_TAG = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern OFFSET_TAG = Pattern.compile("\\[offset:\\s*([+-]?\\d+)]",
            Pattern.CASE_INSENSITIVE);

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Focus Lyrics");
        thread.setDaemon(true);
        return thread;
    });

    private final Map<String, LyricsTrack> cache = Collections.synchronizedMap(
            new LinkedHashMap<String, LyricsTrack>(64, 0.75F, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, LyricsTrack> eldest) {
                    return size() > MAX_CACHE;
                }
            });

    private final Map<String, Boolean> pending = new ConcurrentHashMap<>();

    private volatile String activeKey = "";
    private volatile LyricsTrack active = LyricsTrack.loading();

    private LyricsService() {
    }

    public static LyricsService getInstance() {
        return INSTANCE;
    }

    public LyricsTrack get(MediaTrack track) {
        if (track == null) {
            return LyricsTrack.notFound();
        }

        String key = key(track);
        LyricsTrack cached = cache.get(key);

        if (cached != null) {
            if (!key.equals(activeKey)) {
                activeKey = key;
                active = cached;
            }

            return cached;
        }

        if (!key.equals(activeKey)) {
            activeKey = key;
            active = LyricsTrack.loading();
        }

        if (pending.size() < MAX_PENDING && pending.put(key, Boolean.TRUE) == null) {
            executor.execute(() -> resolve(key, track));
        }

        return key.equals(activeKey) ? active : LyricsTrack.loading();
    }

    private void resolve(String key, MediaTrack track) {
        LyricsTrack result;

        try {
            result = fetch(track);
        } catch (RuntimeException exception) {
            result = LyricsTrack.notFound();
        } finally {
            pending.remove(key);
        }

        cache.put(key, result);

        if (key.equals(activeKey)) {
            active = result;
        }
    }

    private static LyricsTrack fetch(MediaTrack track) {
        JsonObject direct = getJson(getUrl(track));

        if (direct != null) {
            LyricsTrack parsed = parse(direct, track);

            if (parsed.getState() != LyricsTrack.State.NOT_FOUND) {
                return parsed;
            }
        }

        JsonArray results = getArray(searchUrl(track));

        if (results != null) {
            for (JsonElement element : results) {
                if (!element.isJsonObject()) {
                    continue;
                }

                LyricsTrack parsed = parse(element.getAsJsonObject(), track);

                if (parsed.getState() != LyricsTrack.State.NOT_FOUND) {
                    return parsed;
                }
            }
        }

        return LyricsTrack.notFound();
    }

    private static LyricsTrack parse(JsonObject object, MediaTrack track) {
        String synced = readString(object, "syncedLyrics");
        String plain = readString(object, "plainLyrics");
        boolean instrumental = object.has("instrumental") && !object.get("instrumental").isJsonNull()
                && object.get("instrumental").getAsBoolean();

        if (synced != null && !synced.isBlank()) {
            List<LyricsTrack.Line> lines = parseLrc(synced);

            if (!lines.isEmpty()) {
                return new LyricsTrack(LyricsTrack.State.SYNCED, lines);
            }
        }

        if (plain != null && !plain.isBlank()) {
            List<LyricsTrack.Line> lines = parsePlain(plain, track.getLengthMillis());

            if (!lines.isEmpty()) {
                return new LyricsTrack(LyricsTrack.State.PLAIN, lines);
            }
        }

        return instrumental ? LyricsTrack.instrumental() : LyricsTrack.notFound();
    }

    private static List<LyricsTrack.Line> parseLrc(String raw) {
        List<LyricsTrack.Line> lines = new ArrayList<>();
        long offset = 0L;
        Matcher offsetMatcher = OFFSET_TAG.matcher(raw);

        if (offsetMatcher.find()) {
            try {
                offset = Long.parseLong(offsetMatcher.group(1));
            } catch (NumberFormatException ignored) {
                offset = 0L;
            }
        }

        for (String rawLine : raw.split("\\r?\\n")) {
            Matcher matcher = TIME_TAG.matcher(rawLine);
            List<Long> times = new ArrayList<>();
            int textStart = 0;

            while (matcher.find()) {
                times.add(toMillis(matcher));
                textStart = matcher.end();
            }

            if (times.isEmpty() || textStart >= rawLine.length()) {
                continue;
            }

            String text = rawLine.substring(textStart).trim();

            if (text.isEmpty()) {
                continue;
            }

            for (long time : times) {
                lines.add(new LyricsTrack.Line(Math.max(0L, time - offset), text));
            }
        }

        lines.sort(Comparator.comparingLong(LyricsTrack.Line::timeMillis));
        return lines;
    }

    private static List<LyricsTrack.Line> parsePlain(String raw, long lengthMillis) {
        List<String> texts = new ArrayList<>();

        for (String rawLine : raw.split("\\r?\\n")) {
            String text = rawLine.trim();

            if (!text.isEmpty()) {
                texts.add(text);
            }
        }

        if (texts.isEmpty()) {
            return List.of();
        }

        long total = lengthMillis > 0L ? lengthMillis : texts.size() * PLAIN_LINE_MILLIS;
        long step = Math.max(1L, total / texts.size());
        List<LyricsTrack.Line> lines = new ArrayList<>(texts.size());

        for (int i = 0; i < texts.size(); i++) {
            lines.add(new LyricsTrack.Line(i * step, texts.get(i)));
        }

        return lines;
    }

    private static long toMillis(Matcher matcher) {
        long minutes = Long.parseLong(matcher.group(1));
        long seconds = Long.parseLong(matcher.group(2));
        String fraction = matcher.group(3);
        long millis = 0L;

        if (fraction != null) {
            if (fraction.length() == 1) {
                millis = Long.parseLong(fraction) * 100L;
            } else if (fraction.length() == 2) {
                millis = Long.parseLong(fraction) * 10L;
            } else {
                millis = Long.parseLong(fraction);
            }
        }

        return minutes * 60000L + seconds * 1000L + millis;
    }

    private static String getUrl(MediaTrack track) {
        StringBuilder builder = new StringBuilder(API_ROOT).append("/get?artist_name=")
                .append(encode(track.getArtist())).append("&track_name=").append(encode(track.getTitle()));

        if (!track.getAlbum().isBlank()) {
            builder.append("&album_name=").append(encode(track.getAlbum()));
        }

        if (track.getLengthMillis() > 0L) {
            builder.append("&duration=").append(Math.round(track.getLengthMillis() / 1000.0D));
        }

        return builder.toString();
    }

    private static String searchUrl(MediaTrack track) {
        return new StringBuilder(API_ROOT).append("/search?track_name=").append(encode(track.getTitle()))
                .append("&artist_name=").append(encode(track.getArtist())).append("&limit=5").toString();
    }

    private static String key(MediaTrack track) {
        return (track.getTitle() + "\u0000" + track.getArtist()).toLowerCase(Locale.ROOT);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String readString(JsonObject object, String name) {
        if (!object.has(name) || object.get(name).isJsonNull()) {
            return null;
        }

        return object.get(name).getAsString();
    }

    private static JsonObject getJson(String url) {
        String body = get(url);

        if (body == null) {
            return null;
        }

        try {
            JsonElement element = new JsonParser().parse(body);
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static JsonArray getArray(String url) {
        String body = get(url);

        if (body == null) {
            return null;
        }

        try {
            JsonElement element = new JsonParser().parse(body);
            return element.isJsonArray() ? element.getAsJsonArray() : null;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static String get(String url) {
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Accept", "application/json");

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }

            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[4096];
                int read;

                while ((read = stream.read(chunk)) != -1) {
                    buffer.write(chunk, 0, read);
                }

                return buffer.toString(StandardCharsets.UTF_8.name());
            }
        } catch (IOException exception) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}
