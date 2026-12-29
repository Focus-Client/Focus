package unlegit.focus.utilities.impl.media;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.utilities.intefaces.IMinecraft;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MediaTracker implements IMinecraft {

    private static final MediaTracker INSTANCE = new MediaTracker();

    private int users;

    public static MediaTracker getInstance() {
        return INSTANCE;
    }

    public static final String SOURCE_WINDOWS = "WINDOWS MEDIA";
    public static final String SOURCE_SPOTIFY = "SPOTIFY";
    public static final String SOURCE_GENERIC = "MEDIA PLAYER";

    private static final String OS_NAME = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    private static final boolean WINDOWS = OS_NAME.contains("win");
    private static final boolean LINUX = OS_NAME.contains("linux") || OS_NAME.contains("nix");

    private static final long POLL_WINDOWS_MILLIS = 250L;
    private static final long POLL_WINDOWS_FALLBACK_MILLIS = 1000L;
    private static final long POLL_LINUX_MILLIS = 500L;
    private static final long LINUX_PLAYER_CACHE_MILLIS = 2000L;
    private static final long RESYNC_THRESHOLD_MILLIS = 250L;
    private static final long COVER_RETRY_MILLIS = 15000L;
    private static final long SESSION_INIT_TIMEOUT_MILLIS = 10000L;
    private static final long QUERY_TIMEOUT_MILLIS = 3000L;
    private static final int COMMAND_TIMEOUT_SECONDS = 3;
    private static final int HTTP_TIMEOUT_MILLIS = 10000;
    private static final int COVER_MAX_SIZE = 160;

    private static final String READY_SENTINEL = "FOCUS_READY";
    private static final String WINRT_FLAG = "FOCUS_WINRT=1";

    private static final Pattern ARTIST_ITEM_PATTERN = Pattern.compile("string \"([^\"]*)\"");
    private static final Pattern MPRIS_SERVICE_PATTERN = Pattern.compile("string \"(org\\.mpris\\.MediaPlayer2\\.[^\"]+)\"");

    private static final String[] INIT_LINES = {
            "$ErrorActionPreference = 'SilentlyContinue'",
            "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
            "$global:focusHasWinRT = $false",
            "try { Add-Type -AssemblyName System.Runtime.WindowsRuntime -ErrorAction Stop; $null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]; $global:focusAsTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0] } catch {}",
            "function FocusAwait($op, $type) { $t = $global:focusAsTask.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(-1) | Out-Null; $t.Result }",
            "try { $global:focusManager = FocusAwait ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]); if ($global:focusManager) { $global:focusHasWinRT = $true } } catch {}",
            "function FocusQuery { $s = $global:focusManager.GetCurrentSession(); if ($s) { $p = FocusAwait ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]); $t = $s.GetTimelineProperties(); $st = $s.GetPlaybackInfo().PlaybackStatus.ToString(); $len = [long]($t.EndTime.TotalMilliseconds) - [long]($t.StartTime.TotalMilliseconds); $pos = [long]($t.Position.TotalMilliseconds); if ($st -eq 'Playing') { $age = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds() - $t.LastUpdatedTime.ToUnixTimeMilliseconds(); if ($age -ge 0 -and $age -le 3600000 -and ($len -le 0 -or $age -le $len)) { $pos = $pos + $age } }; if ($len -gt 0 -and $pos -gt $len) { $pos = $len }; if ($pos -lt 0) { $pos = 0 }; Write-Output ('TITLE=' + $p.Title); Write-Output ('ARTIST=' + $p.Artist); Write-Output ('ALBUM=' + $p.AlbumTitle); Write-Output ('POSITION=' + $pos); Write-Output ('LENGTH=' + $len); Write-Output ('STATUS=' + $st); Write-Output ('APP=' + $s.SourceAppUserModelId) } }",
            "function FocusFallback { $p = Get-Process | Where-Object { $_.MainWindowTitle -ne '' -and ($_.ProcessName -match 'spotify|chrome|msedge|firefox|vlc|foobar2000|aimp|wmplayer|mpc-hc') } | Select-Object -First 1; if ($p) { $title = $p.MainWindowTitle; if ($title -and $title -ne 'Spotify') { if ($title -match '^(.*?) - (.*)$') { Write-Output ('ARTIST=' + $matches[1]); Write-Output ('TITLE=' + $matches[2]) } else { Write-Output ('TITLE=' + $title) }; Write-Output 'STATUS=Playing'; Write-Output ('APP=' + $p.ProcessName) } } }",
            "if ($global:focusHasWinRT) { Write-Output 'FOCUS_WINRT=1' } else { Write-Output 'FOCUS_WINRT=0' }",
            "Write-Output '" + READY_SENTINEL + "'"
    };

    private static final String QUERY_PREFIX = "if ($global:focusHasWinRT) { FocusQuery } else { FocusFallback }; Write-Output '";

    private static final Pattern TITLE_WIN = Pattern.compile("^TITLE=(.*)$", Pattern.MULTILINE);
    private static final Pattern ARTIST_WIN = Pattern.compile("^ARTIST=(.*)$", Pattern.MULTILINE);
    private static final Pattern ALBUM_WIN = Pattern.compile("^ALBUM=(.*)$", Pattern.MULTILINE);
    private static final Pattern POSITION_WIN = Pattern.compile("^POSITION=(\\d+)", Pattern.MULTILINE);
    private static final Pattern LENGTH_WIN = Pattern.compile("^LENGTH=(\\d+)", Pattern.MULTILINE);
    private static final Pattern STATUS_WIN = Pattern.compile("^STATUS=(.*)$", Pattern.MULTILINE);
    private static final Pattern APP_WIN = Pattern.compile("^APP=(.*)$", Pattern.MULTILINE);

    private static final Pattern TITLE_DBUS = Pattern.compile("string \"xesam:title\"\\s+variant\\s+string \"([^\"]*)\"");
    private static final Pattern ALBUM_DBUS = Pattern.compile("string \"xesam:album\"\\s+variant\\s+string \"([^\"]*)\"");
    private static final Pattern ARTISTS_DBUS = Pattern.compile("string \"xesam:artist\"\\s+variant\\s+array \\[([^\\]]*)]");
    private static final Pattern ART_DBUS = Pattern.compile("string \"mpris:artUrl\"\\s+variant\\s+string \"([^\"]*)\"");
    private static final Pattern LENGTH_DBUS = Pattern.compile("string \"mpris:length\"\\s+variant\\s+(?:uint64|int64) (\\d+)");
    private static final Pattern STATUS_DBUS = Pattern.compile("string \"PlaybackStatus\"\\s+variant\\s+string \"(\\w+)\"");
    private static final Pattern POSITION_DBUS = Pattern.compile("variant\\s+int64\\s+(-?\\d+)");

    private static final class Anchor {
        private final long position;
        private final long time;
        private final boolean playing;
        private final long length;

        private Anchor(long position, long time, boolean playing, long length) {
            this.position = position;
            this.time = time;
            this.playing = playing;
            this.length = length;
        }
    }

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Focus Media Tracker");
        thread.setDaemon(true);
        return thread;
    });

    private final ExecutorService coverExecutor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Focus Media Cover");
        thread.setDaemon(true);
        return thread;
    });

    private final Object sessionLock = new Object();
    private final AtomicLong sentinelCounter = new AtomicLong();

    private volatile ScheduledFuture<?> pollTask;
    private volatile boolean running;
    private volatile int generation;

    private Process psProcess;
    private BufferedWriter psWriter;
    private volatile BlockingQueue<String> psOutput;
    private volatile boolean windowsWinRT;

    private List<String> linuxPlayers = new ArrayList<>();
    private long linuxPlayersAt;

    private volatile MediaTrack track;
    private volatile ResourceLocation coverLocation;
    private volatile Anchor anchor;

    private volatile String coverKey = "";
    private volatile String coverFailedKey;
    private volatile long coverFailedAt;

    public boolean isSupported() {
        return WINDOWS || LINUX;
    }

    public MediaTrack getTrack() {
        return track;
    }

    public ResourceLocation getCoverLocation() {
        return coverLocation;
    }

    public long getLengthMillis() {
        MediaTrack current = track;
        return current != null ? current.getLengthMillis() : 0L;
    }

    public synchronized void start() {
        users++;
        if (running || !isSupported()) return;
        running = true;
        int current = ++generation;
        pollTask = scheduler.schedule(() -> pollSafely(current), 0L, TimeUnit.MILLISECONDS);
    }

    public synchronized void stop() {
        if (users == 0 || --users > 0) return;
        running = false;
        generation++;
        if (pollTask != null) {
            pollTask.cancel(true);
            pollTask = null;
        }
        track = null;
        anchor = null;
        coverLocation = null;
        coverKey = "";
        scheduler.execute(this::closeSession);
    }

    public long getPositionMillis() {
        Anchor current = anchor;
        if (track == null || current == null) return 0L;
        long position = current.playing
                ? current.position + (System.currentTimeMillis() - current.time)
                : current.position;
        return current.length > 0L ? clamp(position, 0L, current.length) : Math.max(0L, position);
    }

    private synchronized void scheduleNext(int expectedGeneration) {
        if (!running || expectedGeneration != generation) return;
        pollTask = scheduler.schedule(() -> pollSafely(expectedGeneration), pollDelay(), TimeUnit.MILLISECONDS);
    }

    private long pollDelay() {
        if (WINDOWS) return windowsWinRT ? POLL_WINDOWS_MILLIS : POLL_WINDOWS_FALLBACK_MILLIS;
        return POLL_LINUX_MILLIS;
    }

    private void pollSafely(int expectedGeneration) {
        if (!running || expectedGeneration != generation) return;
        try {
            if (WINDOWS) refreshWindows();
            else if (LINUX) refreshLinux();
        } catch (Exception exception) {
            track = null;
        } finally {
            scheduleNext(expectedGeneration);
        }
    }

    private void refreshLinux() {
        List<String> players = linuxPlayers();
        if (players.isEmpty()) {
            track = null;
            return;
        }

        String bestPlayer = null;
        String bestReply = null;

        for (String player : players) {
            String reply = runCommand("dbus-send", "--print-reply", "--session",
                    "--dest=" + player, "/org/mpris/MediaPlayer2",
                    "org.freedesktop.DBus.Properties.GetAll", "string:org.mpris.MediaPlayer2.Player");

            if (reply == null) continue;

            if ("Playing".equalsIgnoreCase(match(STATUS_DBUS, reply))) {
                bestPlayer = player;
                bestReply = reply;
                break;
            }

            if (bestReply == null) {
                bestPlayer = player;
                bestReply = reply;
            }
        }

        if (bestReply == null) {
            linuxPlayersAt = 0L;
            track = null;
            return;
        }

        String title = match(TITLE_DBUS, bestReply);
        if (title == null || title.trim().isEmpty()) {
            track = null;
            return;
        }

        String album = match(ALBUM_DBUS, bestReply);
        String artistsBlock = match(ARTISTS_DBUS, bestReply);
        String artUrl = match(ART_DBUS, bestReply);
        String length = match(LENGTH_DBUS, bestReply);
        boolean playing = "Playing".equalsIgnoreCase(match(STATUS_DBUS, bestReply));

        StringBuilder artists = new StringBuilder();
        if (artistsBlock != null) {
            Matcher artistMatcher = ARTIST_ITEM_PATTERN.matcher(artistsBlock);
            while (artistMatcher.find()) {
                if (artists.length() > 0) artists.append(", ");
                artists.append(artistMatcher.group(1));
            }
        }

        long sentAt = System.currentTimeMillis();
        String positionReply = runCommand("dbus-send", "--print-reply", "--session",
                "--dest=" + bestPlayer, "/org/mpris/MediaPlayer2",
                "org.freedesktop.DBus.Properties.Get", "string:org.mpris.MediaPlayer2.Player", "string:Position");
        long receivedAt = System.currentTimeMillis();

        String position = positionReply == null ? null : match(POSITION_DBUS, positionReply);
        long positionMillis = position == null ? -1L : Math.max(0L, Long.parseLong(position) / 1000L);
        String source = bestPlayer.contains("spotify") ? SOURCE_SPOTIFY : SOURCE_GENERIC;

        apply(title, artists.toString(), album == null ? "" : album,
                length == null ? 0L : Long.parseLong(length) / 1000L,
                positionMillis, sentAt + (receivedAt - sentAt) / 2L, playing,
                artUrl == null ? "" : artUrl.replace("open.spotify.com", "i.scdn.co"),
                source);
    }

    private List<String> linuxPlayers() {
        long now = System.currentTimeMillis();
        if (linuxPlayers.isEmpty() || now - linuxPlayersAt > LINUX_PLAYER_CACHE_MILLIS) {
            linuxPlayers = findLinuxMprisPlayers();
            linuxPlayersAt = now;
        }
        return linuxPlayers;
    }

    private List<String> findLinuxMprisPlayers() {
        List<String> players = new ArrayList<>();
        String output = runCommand("dbus-send", "--session", "--dest=org.freedesktop.DBus",
                "--type=method_call", "--print-reply", "/org/freedesktop/DBus",
                "org.freedesktop.DBus.ListNames");

        if (output != null) {
            Matcher matcher = MPRIS_SERVICE_PATTERN.matcher(output);
            while (matcher.find()) players.add(matcher.group(1));
        }
        return players;
    }

    private void refreshWindows() {
        synchronized (sessionLock) {
            if (!sessionAlive() && !startSession()) {
                closeSessionLocked();
                track = null;
                return;
            }

            String sentinel = "FOCUS_END_" + sentinelCounter.incrementAndGet();
            psOutput.clear();

            long sentAt = System.currentTimeMillis();
            try {
                writeLine(QUERY_PREFIX + sentinel + "'");
            } catch (IOException exception) {
                closeSessionLocked();
                track = null;
                return;
            }

            List<String> lines = readUntil(sentinel, QUERY_TIMEOUT_MILLIS);
            long receivedAt = System.currentTimeMillis();

            if (lines == null) {
                closeSessionLocked();
                track = null;
                return;
            }

            parseWindowsReply(lines, sentAt + (receivedAt - sentAt) / 2L);
        }
    }

    private void parseWindowsReply(List<String> lines, long capturedAt) {
        String reply = String.join("\n", lines);

        String title = match(TITLE_WIN, reply);
        if (title == null || title.trim().isEmpty()) {
            track = null;
            return;
        }

        String artist = match(ARTIST_WIN, reply);
        String album = match(ALBUM_WIN, reply);
        String position = match(POSITION_WIN, reply);
        String length = match(LENGTH_WIN, reply);
        String status = match(STATUS_WIN, reply);
        String app = match(APP_WIN, reply);

        String source = app != null && app.toLowerCase(Locale.ROOT).contains("spotify") ? SOURCE_SPOTIFY : SOURCE_WINDOWS;
        String normalizedStatus = status == null ? "" : status.trim();

        apply(title.trim(), artist == null ? "" : artist.trim(), album == null ? "" : album.trim(),
                length == null ? 0L : Long.parseLong(length.trim()),
                position == null ? -1L : Long.parseLong(position.trim()),
                capturedAt,
                normalizedStatus.equalsIgnoreCase("Playing") || normalizedStatus.equals("4"),
                "", source);
    }

    private boolean sessionAlive() {
        return psProcess != null && psProcess.isAlive() && psWriter != null && psOutput != null;
    }

    private boolean startSession() {
        closeSessionLocked();
        try {
            ProcessBuilder builder = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-ExecutionPolicy", "Bypass");
            builder.redirectErrorStream(true);
            psProcess = builder.start();
            psWriter = new BufferedWriter(new OutputStreamWriter(psProcess.getOutputStream(), StandardCharsets.UTF_8));

            BlockingQueue<String> queue = new LinkedBlockingQueue<>();
            psOutput = queue;

            BufferedReader reader = new BufferedReader(new InputStreamReader(psProcess.getInputStream(), StandardCharsets.UTF_8));
            Thread readerThread = new Thread(() -> {
                try {
                    String line;
                    while ((line = reader.readLine()) != null) queue.offer(line);
                } catch (IOException ignored) {
                }
            }, "Focus Media PS Reader");
            readerThread.setDaemon(true);
            readerThread.start();

            for (String line : INIT_LINES) writeLine(line);

            List<String> lines = readUntil(READY_SENTINEL, SESSION_INIT_TIMEOUT_MILLIS);
            if (lines == null) {
                closeSessionLocked();
                return false;
            }

            boolean winRt = false;
            for (String line : lines) {
                if (line.trim().equals(WINRT_FLAG)) {
                    winRt = true;
                    break;
                }
            }
            windowsWinRT = winRt;
            return true;
        } catch (IOException exception) {
            closeSessionLocked();
            return false;
        }
    }

    private void writeLine(String line) throws IOException {
        psWriter.write(line);
        psWriter.newLine();
        psWriter.flush();
    }

    private List<String> readUntil(String sentinel, long timeoutMillis) {
        BlockingQueue<String> queue = psOutput;
        if (queue == null) return null;

        List<String> lines = new ArrayList<>();
        long deadline = System.currentTimeMillis() + timeoutMillis;

        while (true) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0L) return null;

            String line;
            try {
                line = queue.poll(remaining, TimeUnit.MILLISECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return null;
            }

            if (line == null) return null;
            if (line.trim().equals(sentinel)) return lines;
            lines.add(line);
        }
    }

    private void closeSession() {
        synchronized (sessionLock) {
            closeSessionLocked();
        }
    }

    private void closeSessionLocked() {
        if (psProcess != null) {
            try {
                if (psWriter != null) psWriter.close();
            } catch (IOException ignored) {
            }
            psProcess.destroyForcibly();
        }
        psProcess = null;
        psWriter = null;
        psOutput = null;
        windowsWinRT = false;
    }

    private void apply(String title, String artists, String album, long lengthMillis, long measuredPositionMillis,
                       long capturedAtMillis, boolean playing, String artUrl, String source) {
        if (!running) return;

        MediaTrack previous = track;
        Anchor current = anchor;
        boolean sameTrack = previous != null && previous.getTitle().equals(title) && previous.getArtist().equals(artists);
        boolean stateChanged = previous == null || previous.isPlaying() != playing;
        boolean positionKnown = measuredPositionMillis >= 0L;

        if (current == null || !sameTrack || stateChanged) {
            anchor = new Anchor(positionKnown ? measuredPositionMillis : 0L, capturedAtMillis, playing, lengthMillis);
        } else if (positionKnown) {
            long expected = current.playing ? current.position + (capturedAtMillis - current.time) : current.position;
            if (Math.abs(measuredPositionMillis - expected) > RESYNC_THRESHOLD_MILLIS || current.length != lengthMillis) {
                anchor = new Anchor(measuredPositionMillis, capturedAtMillis, playing, lengthMillis);
            }
        } else if (current.length != lengthMillis) {
            anchor = new Anchor(current.position, current.time, current.playing, lengthMillis);
        }

        track = new MediaTrack(title, artists, album, lengthMillis, Math.max(0L, measuredPositionMillis), playing, source);

        updateCover(artUrl, title, artists);
    }

    private void updateCover(String artUrl, String title, String artists) {
        String key = artUrl == null || artUrl.trim().isEmpty() ? title + "\u0000" + artists : artUrl;
        if (key.equals(coverKey)) return;
        if (key.equals(coverFailedKey) && System.currentTimeMillis() - coverFailedAt < COVER_RETRY_MILLIS) return;
        coverKey = key;
        coverExecutor.execute(() -> fetchCover(key, artUrl, title, artists));
    }

    private void fetchCover(String key, String artUrl, String title, String artists) {
        try {
            String resolvedUrl = artUrl;
            if (resolvedUrl == null || resolvedUrl.trim().isEmpty()) {
                byte[] body = httpGetBytes("https://itunes.apple.com/search?media=music&entity=song&limit=1&term="
                        + URLEncoder.encode(artists + " " + title, StandardCharsets.UTF_8));
                if (body == null) {
                    markCoverFailed(key);
                    return;
                }

                JsonArray results = new JsonParser().parse(new String(body, StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonArray("results");
                if (results == null || results.size() == 0) {
                    markCoverFailed(key);
                    return;
                }

                resolvedUrl = results.get(0).getAsJsonObject().get("artworkUrl100").getAsString()
                        .replace("100x100", "600x600");
            }

            byte[] imageBytes = resolvedUrl.startsWith("file://")
                    ? readFileBytes(resolvedUrl.substring(7))
                    : httpGetBytes(resolvedUrl);

            if (imageBytes == null) {
                markCoverFailed(key);
                return;
            }

            BufferedImage sourceImage = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (sourceImage == null) {
                markCoverFailed(key);
                return;
            }

            BufferedImage scaledImage = scaleDown(sourceImage, COVER_MAX_SIZE);
            ResourceLocation location = new ResourceLocation("focus", "media/cover_" + System.nanoTime());

            mc.addScheduledTask(() -> {
                if (!key.equals(coverKey)) return;
                try {
                    ResourceLocation previous = coverLocation;
                    mc.getTextureManager().loadTexture(location, new DynamicTexture(scaledImage));
                    coverLocation = location;
                    coverFailedKey = null;
                    if (previous != null) mc.getTextureManager().deleteTexture(previous);
                } catch (Exception exception) {
                    markCoverFailed(key);
                }
            });
        } catch (Exception exception) {
            markCoverFailed(key);
        }
    }

    private byte[] readFileBytes(String path) {
        try {
            return Files.readAllBytes(Paths.get(path));
        } catch (IOException exception) {
            return null;
        }
    }

    private BufferedImage scaleDown(BufferedImage source, int maxSize) {
        int width = source.getWidth();
        int height = source.getHeight();
        if (width <= maxSize && height <= maxSize) return source;

        double scale = Math.min((double) maxSize / width, (double) maxSize / height);
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        BufferedImage scaled = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        graphics.dispose();
        return scaled;
    }

    private void markCoverFailed(String key) {
        coverFailedKey = key;
        coverFailedAt = System.currentTimeMillis();
        if (key.equals(coverKey)) coverKey = "";
    }

    private byte[] httpGetBytes(String urlString) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlString).openConnection();
        try {
            connection.setConnectTimeout(HTTP_TIMEOUT_MILLIS);
            connection.setReadTimeout(HTTP_TIMEOUT_MILLIS);
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "Focus-Client/1.0");

            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) return null;

            try (InputStream stream = connection.getInputStream()) {
                return stream.readAllBytes();
            }
        } finally {
            connection.disconnect();
        }
    }

    private long clamp(long value, long min, long max) {
        return value < min ? min : Math.min(value, max);
    }

    private String match(Pattern pattern, String reply) {
        Matcher matcher = pattern.matcher(reply);
        return matcher.find() ? matcher.group(1) : null;
    }

    private String runCommand(String... command) {
        Process process = null;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();

            if (!process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return null;
            }

            if (process.exitValue() != 0) return null;
            return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            if (process != null) process.destroyForcibly();
            return null;
        } catch (InterruptedException exception) {
            if (process != null) process.destroyForcibly();
            Thread.currentThread().interrupt();
            return null;
        }
    }
}