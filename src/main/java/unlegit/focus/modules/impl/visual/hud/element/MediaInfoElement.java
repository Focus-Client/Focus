package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiClip;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.DraggableHudElement;
import unlegit.focus.modules.impl.visual.hud.HudBorders;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudPanel;
import unlegit.focus.modules.impl.visual.hud.HudText;
import unlegit.focus.modules.impl.visual.hud.HudTransform;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.media.LyricsService;
import unlegit.focus.utilities.impl.media.LyricsTrack;
import unlegit.focus.utilities.impl.media.MediaTrack;
import unlegit.focus.utilities.impl.media.MediaTracker;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class MediaInfoElement extends DraggableHudElement implements HudPanel {

    public static final String COMPONENT_KEY = "MediaInfo";
    public static final String LYRICS_COMPONENT_KEY = "MediaLyrics";

    private static final String TITLE = "Media Info";
    private static final String PAUSE_SYMBOL = "\u266B";
    private static final long PAUSE_THRESHOLD_MILLIS = 10000L;
    private static final long PAUSE_LEAD_IN_MILLIS = 1500L;
    private static final int HEADER_HEIGHT = 12;
    private static final int PADDING = 2;
    private static final int TEXT_PADDING = 2;
    private static final int PANEL_WIDTH = 140;
    private static final int LYRICS_WIDTH = 280;
    private static final int LYRICS_PADDING = 4;
    private static final int LYRICS_LINES = 3;
    private static final int VISUALIZER_BARS = 8;
    private static final float VISUALIZER_BAR_WIDTH = 1.1F;
    private static final float VISUALIZER_GAP = 2.0F;
    private static final float VISUALIZER_TEXT_GAP = 2.0F;
    private static final float VISUALIZER_WIDTH = VISUALIZER_BARS * VISUALIZER_BAR_WIDTH
            + (VISUALIZER_BARS - 1) * VISUALIZER_GAP;
    private static final float VISUALIZER_MIN_HEIGHT = 2.0F;
    private static final int COLOR_VISUALIZER_LOW = new Color(125, 125, 125).getRGB();
    private static final float TITLE_SCROLL_SPEED = 26.0F;
    private static final float TITLE_HOLD_MILLIS = 1800.0F;
    private static final float TITLE_GAP = 28.0F;
    private static final float LYRICS_SMOOTH_TIME = 0.34F;
    private static final float LYRICS_SNAP_DISTANCE = 6.0F;
    private static final float LYRICS_VISIBLE_RANGE = 1.8F;
    private static final long LYRICS_LEAD_MILLIS = 160L;
    private static final double POSITION_CORRECTION_SPEED = 8.0D;
    private static final double POSITION_SNAP_MILLIS = 1500.0D;
    private static final float LYRICS_ACTIVE_SCALE = 1.35F;
    private static final float INSIDE_ACTIVE_SCALE = 1.18F;
    private static final int COLOR_WHITE = Color.WHITE.getRGB();
    private static final int COLOR_LABEL = new Color(190, 190, 190).getRGB();
    private static final int COLOR_TIME = new Color(165, 165, 165).getRGB();
    private static final int COLOR_DIM = new Color(145, 145, 145).getRGB();

    private static final String[] PREVIEW_LYRICS = {
            "Time moves slowly",
            "When the music starts to play",
            "And the words fall into place"
    };

    private static final Method LINE_TIME_METHOD = resolveLineTimeMethod();

    private record DisplayLine(long timeMillis, String text) {
    }

    private final LyricsArea lyricsArea;
    private final MediaTracker tracker = MediaTracker.getInstance();

    private boolean trackerStarted;
    private float lyricScroll = 1.0F;
    private float lyricVelocity;
    private double smoothedPosition = -1.0D;
    private long lastLyricFrame;
    private String lyricTrackKey = "";
    private LyricsTrack.State lyricState = LyricsTrack.State.NOT_FOUND;
    private List<LyricsTrack.Line> cachedSourceLines;
    private List<DisplayLine> cachedDisplayLines = List.of();
    private final float[] visualizerHeights = new float[VISUALIZER_BARS];
    private final long visualizerStartedAt = System.nanoTime();
    private long lastVisualizerFrame;

    public MediaInfoElement() {
        super(COMPONENT_KEY, 4.0D, new ScaledResolution(mc).getScaledHeight() / 3.0D + 60.0D,
                PANEL_WIDTH, HEADER_HEIGHT, HEADER_HEIGHT);
        ScaledResolution resolution = new ScaledResolution(mc);
        lyricsArea = new LyricsArea((resolution.getScaledWidth() - LYRICS_WIDTH) / 2.0D,
                resolution.getScaledHeight() * 0.68D);
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.mediaInfo.getValue() || HudModule.mediaLyrics.getValue() != HudModule.LyricsMode.OFF;
    }

    @Override
    public void render(HudContext context) {
        HudModule hud = context.hud();
        boolean mediaEnabled = HudModule.mediaInfo.getValue();
        HudModule.LyricsMode lyricsMode = HudModule.mediaLyrics.getValue();
        boolean lyricsEnabled = lyricsMode == HudModule.LyricsMode.SEPARATE
                || (lyricsMode == HudModule.LyricsMode.INSIDE && mediaEnabled);

        if (!mediaEnabled && !lyricsEnabled) {
            ensureTracker();
            drawMediaInfo(hud, tracker.getTrack(), null, mc.currentScreen instanceof GuiChat);
            hideLyrics();
            return;
        }

        ensureTracker();

        MediaTrack track = tracker.getTrack();
        boolean chatOpen = mc.currentScreen instanceof GuiChat;
        LyricsTrack lyrics = lyricsEnabled ? updateLyrics(track) : null;

        if (mediaEnabled) {
            drawMediaInfo(hud, track, lyricsMode == HudModule.LyricsMode.INSIDE ? lyrics : null, chatOpen);
        } else {
            hideInfo();
        }

        if (lyricsMode == HudModule.LyricsMode.SEPARATE) {
            drawLyrics(hud, track, lyrics, chatOpen);
        } else {
            hideLyrics();
        }
    }

    @Override
    public List<Rectangle2D> notificationAreas() {
        return areas(this, lyricsArea);
    }

    @Override
    public void reset() {
        hideInfo();
        hideLyrics();
        lyricScroll = 1.0F;
        lyricVelocity = 0.0F;
        smoothedPosition = -1.0D;
        lastLyricFrame = 0L;
        lyricTrackKey = "";
        lyricState = LyricsTrack.State.NOT_FOUND;
        cachedSourceLines = null;
        cachedDisplayLines = List.of();
        java.util.Arrays.fill(visualizerHeights, VISUALIZER_MIN_HEIGHT);
        lastVisualizerFrame = 0L;
    }

    @Override
    public void disable() {
        stopTracker();
        reset();
    }

    private void ensureTracker() {
        if (!trackerStarted) {
            tracker.start();
            trackerStarted = true;
        }
    }

    private void stopTracker() {
        if (trackerStarted) {
            tracker.stop();
            trackerStarted = false;
        }
    }

    private void hideInfo() {
        setSize(0.0D, 0.0D);
    }

    private void hideLyrics() {
        lyricsArea.setSize(0.0D, 0.0D);
    }

    private LyricsTrack updateLyrics(MediaTrack track) {
        long now = System.nanoTime();
        float delta = lastLyricFrame == 0L ? 0.016F
                : Math.min((now - lastLyricFrame) / 1_000_000_000.0F, 0.1F);
        lastLyricFrame = now;

        if (track == null) {
            lyricTrackKey = "";
            lyricState = LyricsTrack.State.NOT_FOUND;
            lyricScroll = 1.0F;
            lyricVelocity = 0.0F;
            smoothedPosition = -1.0D;
            cachedSourceLines = null;
            cachedDisplayLines = List.of();
            return LyricsTrack.notFound();
        }

        LyricsTrack lyrics = LyricsService.getInstance().get(track);
        String key = track.getTitle() + "\u0000" + track.getArtist();
        boolean trackChanged = !key.equals(lyricTrackKey);
        long position = updateSmoothedPosition(track.isPlaying(), trackChanged, delta) + LYRICS_LEAD_MILLIS;
        List<DisplayLine> displayLines = lyrics.isTimed() ? getDisplayLines(lyrics) : List.of();

        if (trackChanged) {
            lyricTrackKey = key;
            lyricState = lyrics.getState();
            snapLyricScroll(Math.max(0, findDisplayIndex(displayLines, lyrics, position)));
        } else if (lyrics.getState() != lyricState) {
            lyricState = lyrics.getState();

            if (lyrics.isTimed()) {
                snapLyricScroll(Math.max(0, findDisplayIndex(displayLines, lyrics, position)));
            }
        }

        if (lyrics.isTimed()) {
            advanceLyricScroll(Math.max(0, findDisplayIndex(displayLines, lyrics, position)), delta);
        }

        return lyrics;
    }

    private long updateSmoothedPosition(boolean playing, boolean snap, float delta) {
        long reported = tracker.getPositionMillis();

        if (snap || smoothedPosition < 0.0D) {
            smoothedPosition = reported;
            return reported;
        }

        if (playing) {
            smoothedPosition += delta * 1000.0D;
        }

        double error = reported - smoothedPosition;

        if (Math.abs(error) > POSITION_SNAP_MILLIS) {
            smoothedPosition = reported;
        } else {
            smoothedPosition += error * (1.0D - Math.exp(-POSITION_CORRECTION_SPEED * delta));
        }

        return Math.round(smoothedPosition);
    }

    private void snapLyricScroll(float target) {
        lyricScroll = target;
        lyricVelocity = 0.0F;
    }

    private void advanceLyricScroll(float target, float delta) {
        float change = lyricScroll - target;

        if (Math.abs(change) > LYRICS_SNAP_DISTANCE) {
            snapLyricScroll(target);
            return;
        }

        float omega = 2.0F / LYRICS_SMOOTH_TIME;
        float x = omega * delta;
        float decay = 1.0F / (1.0F + x + 0.48F * x * x + 0.235F * x * x * x);
        float temp = (lyricVelocity + omega * change) * delta;

        lyricVelocity = (lyricVelocity - omega * temp) * decay;
        lyricScroll = target + (change + temp) * decay;

        if (Math.abs(lyricScroll - target) < 0.0005F && Math.abs(lyricVelocity) < 0.001F) {
            snapLyricScroll(target);
        }
    }

    private List<DisplayLine> getDisplayLines(LyricsTrack lyrics) {
        List<LyricsTrack.Line> raw = lyrics.getLines();
        if (raw == null || raw.isEmpty()) {
            cachedSourceLines = raw;
            cachedDisplayLines = List.of();
            return cachedDisplayLines;
        }

        if (raw == cachedSourceLines) {
            return cachedDisplayLines;
        }

        cachedSourceLines = raw;

        if (LINE_TIME_METHOD == null) {
            List<DisplayLine> fallback = new ArrayList<>(raw.size());
            for (LyricsTrack.Line line : raw) {
                String text = line.text();
                fallback.add(new DisplayLine(-1L, (text == null || text.isBlank()) ? PAUSE_SYMBOL : text));
            }
            cachedDisplayLines = fallback;
            return cachedDisplayLines;
        }

        List<DisplayLine> built = new ArrayList<>(raw.size() + 4);
        for (int i = 0; i < raw.size(); i++) {
            LyricsTrack.Line current = raw.get(i);
            long t = invokeLineTime(current);
            String text = current.text();
            boolean blank = text == null || text.isBlank();

            if (i == 0 && t >= PAUSE_THRESHOLD_MILLIS) {
                built.add(new DisplayLine(0L, PAUSE_SYMBOL));
            }

            if (blank) {
                built.add(new DisplayLine(t, PAUSE_SYMBOL));
            } else {
                built.add(new DisplayLine(t, text));
            }

            if (i + 1 < raw.size()) {
                long nextT = invokeLineTime(raw.get(i + 1));
                if (t >= 0L && nextT > t && nextT - t >= PAUSE_THRESHOLD_MILLIS) {
                    long pauseStart = blank ? t : Math.min(nextT - 1000L, t + PAUSE_LEAD_IN_MILLIS);
                    if (!blank && pauseStart > t) {
                        built.add(new DisplayLine(pauseStart, PAUSE_SYMBOL));
                    }
                }
            }
        }

        cachedDisplayLines = built;
        return cachedDisplayLines;
    }

    private static int findDisplayIndex(List<DisplayLine> displayLines, LyricsTrack lyrics, long positionMillis) {
        if (displayLines.isEmpty()) {
            return lyrics.indexAt(positionMillis);
        }

        if (LINE_TIME_METHOD == null) {
            return lyrics.indexAt(positionMillis);
        }

        int found = 0;
        for (int i = 0; i < displayLines.size(); i++) {
            long t = displayLines.get(i).timeMillis();
            if (t >= 0L && t <= positionMillis) {
                found = i;
            } else if (t > positionMillis) {
                break;
            }
        }
        return found;
    }

    private void drawMediaInfo(HudModule hud, MediaTrack track, LyricsTrack lyrics, boolean chatOpen) {
        CustomFontRenderer font = font(hud);
        HudModule.LyricsMode lyricsMode = HudModule.mediaLyrics.getValue();
        boolean showLyrics = (track == null && HudModule.mediaInfo.getValue()
                && lyricsMode == HudModule.LyricsMode.INSIDE)
                || (lyrics != null && (lyrics.isTimed()
                || lyrics.getState() == LyricsTrack.State.LOADING || chatOpen));
        float lineHeight = font.getHeight();
        float insideSpacing = Math.max(13.0F, lineHeight + 3.0F);
        float lyricsHeight = LYRICS_LINES * insideSpacing;
        float titleY = HEADER_HEIGHT + 2;
        float artistY = titleY + lineHeight + 2;
        float barY = artistY + lineHeight + 5.0F;
        float timeY = barY + 5.0F;
        float lyricsTop = timeY + lineHeight + 2;
        int panelHeight = (int) Math.ceil((showLyrics ? lyricsTop + lyricsHeight : timeY + lineHeight) + PADDING);

        setSize(PANEL_WIDTH, panelHeight);

        String title = track == null ? "Nothing Playing" : track.getTitle();
        String artist = track == null ? "Waiting for media" : track.getArtist();
        long position = track == null ? 84000L : tracker.getPositionMillis();
        long length = track == null ? 238000L : tracker.getLengthMillis();
        float progress = length > 0L ? (float) ((double) position / length) : 0.0F;

        if (artist.isBlank()) {
            artist = "Unknown Artist";
        }

        HudTransform.push(getX(), getY(), HudModule.scale());

        try {
            panelHeader(font, TITLE);
            panelBody();

            float textWidth = PANEL_WIDTH - TEXT_PADDING * 2.0F - VISUALIZER_WIDTH - VISUALIZER_TEXT_GAP;

            font.drawStringWithShadow(HudText.fit(font, artist, textWidth), TEXT_PADDING, artistY, COLOR_LABEL);

            drawVisualizer(track != null && track.isPlaying(), titleY, artistY + lineHeight - titleY + 2.0F);

            Render2DUtils.drawProgressBar(progress, PANEL_WIDTH / 2.0F, barY, PANEL_WIDTH - PADDING * 2.0F, 2.0F);

            String elapsed = formatTime(position);
            String total = formatTime(length);

            font.drawStringWithShadow(elapsed, PADDING, timeY, COLOR_TIME);
            font.drawStringWithShadow(total, PANEL_WIDTH - PADDING - font.getStringWidthF(total), timeY, COLOR_TIME);

            if (showLyrics) {
                drawLyricsArea(font, this, lyrics, 0.0F, lyricsTop, PANEL_WIDTH, lyricsHeight,
                        insideSpacing, INSIDE_ACTIVE_SCALE, chatOpen, track);
            }

            panelBorder();

            // last on purpose, so the title sits above every background/border in the panel
            GuiClip.beginLocal(getX(), getY(), TEXT_PADDING - 1, titleY + 1, textWidth, lineHeight,
                    HudModule.scale());

            try {
                drawScrollingTitle(font, title, TEXT_PADDING, titleY, textWidth);
            } finally {
                GuiClip.end();
            }
        } finally {
            HudTransform.pop();
        }
    }

    private void drawVisualizer(boolean playing, float top, float height) {
        long now = System.nanoTime();
        float delta = lastVisualizerFrame == 0L ? 0.016F
                : Math.min((now - lastVisualizerFrame) / 1_000_000_000.0F, 0.1F);
        lastVisualizerFrame = now;

        float time = (now - visualizerStartedAt) / 1_000_000_000.0F;
        float amplitude = playing ? 1.0F : 0.3F;
        float usableHeight = Math.max(1.0F, height - VISUALIZER_MIN_HEIGHT);
        float left = PANEL_WIDTH - PADDING - VISUALIZER_WIDTH;
        int accent = GuiAccent.accentRgb();

        for (int i = 0; i < VISUALIZER_BARS; i++) {
            float phase = i * 1.13F;
            float wave = (float) (Math.sin(time * 3.4D + phase) * 0.55D
                    + Math.sin(time * 1.9D + phase * 1.7D) * 0.3D
                    + Math.sin(time * 6.1D + phase * 0.4D) * 0.15D);
            float target = VISUALIZER_MIN_HEIGHT + Math.max(0.0F, wave) * usableHeight * amplitude;
            float factor = 1.0F - (float) Math.exp(-16.0F * delta);

            visualizerHeights[i] += (target - visualizerHeights[i]) * factor;

            float barHeight = Math.max(VISUALIZER_MIN_HEIGHT, visualizerHeights[i]);
            float barX = left + i * (VISUALIZER_BAR_WIDTH + VISUALIZER_GAP);
            float barY = top + (height - barHeight) / 2.0F;
            float strength = Math.min(1.0F, (barHeight - VISUALIZER_MIN_HEIGHT) / usableHeight * 1.2F);
            int color = ColorUtils.interpolateColor(COLOR_VISUALIZER_LOW, accent, strength);

            Gui.drawRect(barX, barY, barX + VISUALIZER_BAR_WIDTH, barY + barHeight, color);
        }
    }

    private void drawLyrics(HudModule hud, MediaTrack track, LyricsTrack lyrics, boolean chatOpen) {
        if (track != null && lyrics != null && !lyrics.isTimed()
                && lyrics.getState() != LyricsTrack.State.LOADING && !chatOpen) {
            hideLyrics();
            return;
        }

        CustomFontRenderer font = lyricsFont(hud);
        float spacing = Math.max(22.0F, font.getHeight() + 12.0F);
        int panelHeight = (int) Math.ceil(LYRICS_PADDING * 2.0F + LYRICS_LINES * spacing);

        lyricsArea.setSize(LYRICS_WIDTH, panelHeight);

        HudTransform.push(lyricsArea.getX(), lyricsArea.getY(), HudModule.scale());

        try {
            Gui.drawRect(0, 0, LYRICS_WIDTH, panelHeight, BgColors.MAIN.getRGB());

            drawLyricsArea(font, lyricsArea, lyrics, LYRICS_PADDING, LYRICS_PADDING,
                    LYRICS_WIDTH - LYRICS_PADDING * 2.0F, LYRICS_LINES * spacing, spacing,
                    LYRICS_ACTIVE_SCALE, chatOpen, track);

            HudBorders.box(0, 0, LYRICS_WIDTH, panelHeight);
        } finally {
            HudTransform.pop();
        }
    }

    private void drawLyricsArea(CustomFontRenderer font, DraggableHudElement owner, LyricsTrack lyrics,
                                float x, float y, float width, float height, float spacing, float maxScale,
                                boolean chatOpen, MediaTrack track) {
        if (track == null) {
            drawPreviewLyrics(font, x, y, width, height, spacing, maxScale);
            return;
        }

        if (lyrics == null || !lyrics.isTimed()) {
            drawStatus(font, statusText(lyrics), x, y, width, height);
            return;
        }

        GuiClip.beginLocal(owner.getX(), owner.getY(), x, y, width, height, HudModule.scale());

        try {
            List<DisplayLine> lines = getDisplayLines(lyrics);
            if (lines.isEmpty()) {
                return;
            }

            float centerY = y + height / 2.0F;
            int base = (int) Math.floor(lyricScroll);
            int first = Math.max(0, base - 2);
            int last = Math.min(lines.size() - 1, base + 3);
            float wrapExtra = font.getHeight() + 1.0F;
            float wrapWidth = width / maxScale;
            float[] positions = new float[last - first + 1];
            float previousHeight = 0.0F;

            for (int i = first; i <= last; i++) {
                boolean wrapped = font.getStringWidthF(lines.get(i).text()) > wrapWidth;
                float lineHeight = spacing + (wrapped ? wrapExtra : 0.0F);

                positions[i - first] = i == first
                        ? 0.0F
                        : positions[i - first - 1] + (previousHeight + lineHeight) / 2.0F;
                previousHeight = lineHeight;
            }

            int current = Math.min(Math.max(base, first), last);
            int next = Math.min(current + 1, last);
            float fraction = Math.max(0.0F, Math.min(1.0F, lyricScroll - base));
            float focus = positions[current - first]
                    + (positions[next - first] - positions[current - first]) * fraction;

            for (int i = first; i <= last; i++) {
                float distance = i - lyricScroll;
                if (Math.abs(distance) > LYRICS_VISIBLE_RANGE) continue;

                drawLyricLine(font, lines.get(i).text(), x, centerY + positions[i - first] - focus,
                        width, distance, maxScale);
            }
        } finally {
            GuiClip.end();
        }
    }

    private static float smoothstep(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    private static void drawLyricLine(CustomFontRenderer font, String text, float areaX, float centerY,
                                      float areaWidth, float distance, float maxScale) {
        float absDistance = Math.abs(distance);
        float prominence = smoothstep(1.0F - absDistance / LYRICS_VISIBLE_RANGE);
        float edgeFade = 1.0F - smoothstep((absDistance - 1.0F) / (LYRICS_VISIBLE_RANGE - 1.0F));
        float scale = 1.0F + (maxScale - 1.0F) * prominence;
        int baseAlpha = (int) ((60.0F + 195.0F * prominence) * edgeFade);

        if (baseAlpha < 4) {
            return;
        }

        int color = withAlpha(ColorUtils.interpolateColor(COLOR_DIM, COLOR_WHITE, prominence), baseAlpha);

        float maxW = areaWidth / maxScale;
        float centerX = areaX + areaWidth / 2.0F;

        HudTransform.pushPivot(centerX, centerY, scale);

        try {
            if (font.getStringWidthF(text) <= maxW) {
                float w = font.getStringWidthF(text);
                font.drawStringWithShadow(text, areaX + (areaWidth - w) / 2.0F, centerY - font.getHeight() / 2.0F, color);
            } else {
                String[] parts = wrapToTwoLines(font, text, maxW);
                String firstLine = HudText.fit(font, parts[0], maxW);
                float lineH = font.getHeight() + 1.0F;
                float startY = centerY - lineH;

                float w1 = font.getStringWidthF(firstLine);
                font.drawStringWithShadow(firstLine, areaX + (areaWidth - w1) / 2.0F, startY, color);

                if (parts[1] != null) {
                    String secondLine = HudText.fit(font, parts[1], maxW);
                    float w2 = font.getStringWidthF(secondLine);
                    font.drawStringWithShadow(secondLine, areaX + (areaWidth - w2) / 2.0F, startY + lineH, color);
                }
            }
        } finally {
            HudTransform.pop();
        }
    }

    private static String[] wrapToTwoLines(CustomFontRenderer font, String text, float maxWidth) {
        String[] words = text.split(" ");
        StringBuilder line1 = new StringBuilder();
        StringBuilder line2 = new StringBuilder();
        boolean second = false;

        for (String w : words) {
            String candidate = ((second ? line2 : line1).length() == 0) ? w : " " + w;
            if (font.getStringWidthF((second ? line2 : line1).toString() + candidate) > maxWidth) {
                if (!second) {
                    second = true;
                    line2.append(w);
                } else {
                    break;
                }
            } else {
                (second ? line2 : line1).append(candidate);
            }
        }

        return new String[]{
                line1.toString(),
                line2.length() > 0 ? line2.toString() : null
        };
    }

    private static Method resolveLineTimeMethod() {
        String[] candidates = {"timeMillis", "timestampMillis", "startMillis", "millis", "time", "timestamp", "getTimeMillis", "getTime"};
        for (String name : candidates) {
            try {
                Method m = LyricsTrack.Line.class.getMethod(name);
                Class<?> rt = m.getReturnType();
                if (rt == long.class || rt == int.class || rt == Long.class || rt == Integer.class) {
                    m.setAccessible(true);
                    return m;
                }
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    private static long invokeLineTime(LyricsTrack.Line line) {
        if (LINE_TIME_METHOD == null || line == null) {
            return -1L;
        }
        try {
            Object val = LINE_TIME_METHOD.invoke(line);
            if (val instanceof Number n) {
                return n.longValue();
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return -1L;
    }

    private static void drawPreviewLyrics(CustomFontRenderer font, float x, float y, float width, float height,
                                          float spacing, float maxScale) {
        float centerY = y + height / 2.0F;
        float active = (PREVIEW_LYRICS.length - 1) / 2.0F;

        for (int i = 0; i < PREVIEW_LYRICS.length; i++) {
            float distance = i - active;
            drawLyricLine(font, PREVIEW_LYRICS[i], x, centerY + distance * spacing, width, distance, maxScale);
        }
    }

    private static void drawStatus(CustomFontRenderer font, String text, float x, float y, float width, float height) {
        if (text.isEmpty()) {
            return;
        }

        float textWidth = font.getStringWidthF(text);
        font.drawStringWithShadow(text, x + (width - textWidth) / 2.0F,
                y + (height - font.getHeight()) / 2.0F, COLOR_LABEL);
    }

    private static String statusText(LyricsTrack lyrics) {
        if (lyrics == null) {
            return "";
        }

        return switch (lyrics.getState()) {
            case LOADING -> "Loading lyrics...";
            case INSTRUMENTAL -> "Instrumental";
            case NOT_FOUND -> "No lyrics found";
            default -> "";
        };
    }

    private static void drawScrollingTitle(CustomFontRenderer font, String text, float x, float y, float maxWidth) {
        float width = font.getStringWidthF(text);

        if (width <= maxWidth) {
            font.drawStringWithShadow(text, x, y, COLOR_WHITE);
            return;
        }

        float distance = width + TITLE_GAP;
        float scrollMillis = distance / TITLE_SCROLL_SPEED * 1000.0F;
        float cycle = TITLE_HOLD_MILLIS + scrollMillis + TITLE_HOLD_MILLIS;
        float time = System.currentTimeMillis() % (long) cycle;
        float offset;

        if (time < TITLE_HOLD_MILLIS) {
            offset = 0.0F;
        } else if (time < TITLE_HOLD_MILLIS + scrollMillis) {
            offset = (time - TITLE_HOLD_MILLIS) / scrollMillis * distance;
        } else {
            offset = distance;
        }

        font.drawStringWithShadow(text, x - offset, y, COLOR_WHITE);
        font.drawStringWithShadow(text, x - offset + distance, y, COLOR_WHITE);
    }

    private static int withAlpha(int color, int alpha) {
        int clamped = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | (clamped << 24);
    }

    private static String formatTime(long millis) {
        long totalSeconds = Math.max(0L, millis) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = totalSeconds % 3600L / 60L;
        long seconds = totalSeconds % 60L;

        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }

        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }

    private static CustomFontRenderer font(HudModule hud) {
        return FontUtils.getFont(HudModule.customFont.getValue() ? "focus" : "mc", 18, (float) HudModule.scale());
    }

    private static CustomFontRenderer lyricsFont(HudModule hud) {
        float resolution = (float) (HudModule.scale() * LYRICS_ACTIVE_SCALE);

        return FontUtils.getFontExact(HudModule.customFont.getValue() ? "focus" : "mc", 26, resolution);
    }

    private static final class LyricsArea extends DraggableHudElement {
        private LyricsArea(double x, double y) {
            super(LYRICS_COMPONENT_KEY, x, y, LYRICS_WIDTH, 0.0D, 0.0D);
        }

        @Override
        public void render(HudContext context) {
        }
    }
}