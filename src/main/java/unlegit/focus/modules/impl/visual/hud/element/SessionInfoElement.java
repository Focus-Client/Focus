package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.ServerData;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.DraggableHudElement;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudPanel;
import unlegit.focus.modules.impl.visual.hud.HudTransform;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class SessionInfoElement extends DraggableHudElement implements HudPanel {

    public static final String COMPONENT_KEY = "SessionInfo";

    private static final String TITLE = "Session Info";
    private static final String LOCAL_SERVER = "Singleplayer";
    private static final int HEADER_HEIGHT = 12;
    private static final int ROW_HEIGHT = 12;
    private static final int PADDING = 2;
    private static final int COLUMN_GAP = 4;
    private static final int MIN_WIDTH = 110;
    private static final long STALE_MILLIS = 5000L;
    private static final int COLOR_WHITE = Color.WHITE.getRGB();
    private static final int COLOR_LABEL = new Color(190, 190, 190).getRGB();

    private String lastServer;
    private String lastUsername;
    private long accumulatedMillis;
    private long segmentStart;
    private long lastActive;
    private int kills;

    public SessionInfoElement() {
        super(COMPONENT_KEY, 4.0D, new ScaledResolution(mc).getScaledHeight() / 3.0D,
                MIN_WIDTH, HEADER_HEIGHT + ROW_HEIGHT * 4, HEADER_HEIGHT);
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.sessionInfo.getValue();
    }

    @Override
    public void render(HudContext context) {
        drawSessionInfo(context.hud());
    }

    @Override
    public void reset() {
        hide();
    }

    @Override
    public void disable() {
        hide();
    }

    @Override
    public void onWorldJoin(WorldJoinEvent event) {
        matchSession();
    }

    @Override
    public void onServerPacket(ServerPacketEvent event) {
        heartbeat();
    }

    @Override
    public void onPlayerKill(PlayerKillEvent event) {
        HudModule hud = HudModule.instance();
        if (hud != null && HudModule.kills.getValue()) {
            kills++;
        }
    }

    private void matchSession() {
        String username = currentUsername();
        String server = currentServer();

        if (server.equals(lastServer) && username.equals(lastUsername)) {
            return;
        }

        lastServer = server;
        lastUsername = username;
        accumulatedMillis = 0L;
        segmentStart = 0L;
        kills = 0;
    }

    private void heartbeat() {
        long now = System.currentTimeMillis();

        if (segmentStart == 0L) {
            segmentStart = now;
        } else if (now - lastActive > STALE_MILLIS) {
            accumulatedMillis += Math.max(0L, lastActive - segmentStart);
            segmentStart = now;
        }

        lastActive = now;
    }

    private long elapsedSeconds(long now) {
        long running = segmentStart == 0L ? 0L : Math.max(0L, now - segmentStart);
        return (accumulatedMillis + running) / 1000L;
    }

    private static String currentUsername() {
        return mc.getSession().getUsername();
    }

    private static String currentServer() {
        ServerData data = mc.getCurrentServerData();

        if (data == null || data.serverIP == null || data.serverIP.isEmpty()) {
            return LOCAL_SERVER;
        }

        return data.serverIP.toLowerCase(Locale.ROOT);
    }

    private void hide() {
        setSize(0.0D, 0.0D);
    }

    private void drawSessionInfo(HudModule hud) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            hide();
            return;
        }

        matchSession();
        heartbeat();

        List<String> labels = new ArrayList<>(4);
        List<String> values = new ArrayList<>(4);

        labels.add("Name");
        values.add(lastUsername);

        if (HudModule.currentServer.getValue()) {
            labels.add("Server");
            values.add(lastServer);
        }

        if (HudModule.kills.getValue()) {
            labels.add("Kills");
            values.add(String.valueOf(kills));
        }

        labels.add("Time");
        values.add(formatDuration(elapsedSeconds(System.currentTimeMillis())));

        CustomFontRenderer font = font(hud);
        int labelWidth = 0;
        int valueWidth = 0;

        for (int i = 0; i < labels.size(); i++) {
            labelWidth = Math.max(labelWidth, font.getStringWidth(labels.get(i)));
            valueWidth = Math.max(valueWidth, font.getStringWidth(values.get(i)));
        }

        int hudWidth = Math.max(MIN_WIDTH, PADDING + labelWidth + COLUMN_GAP + valueWidth + PADDING);
        int hudHeight = HEADER_HEIGHT + labels.size() * ROW_HEIGHT;

        setSize(hudWidth, hudHeight);

        HudTransform.push(getX(), getY(), HudModule.scale());

        try {
            panelHeader(font, TITLE);
            panelBody();

            int rowY = HEADER_HEIGHT + (ROW_HEIGHT - font.getHeight()) / 2;

            for (int i = 0; i < labels.size(); i++) {
                font.drawStringWithShadow(labels.get(i), PADDING, rowY, COLOR_LABEL);
                font.drawStringWithShadow(values.get(i), hudWidth - PADDING - font.getStringWidthF(values.get(i)), rowY,
                        COLOR_WHITE);

                rowY += ROW_HEIGHT;
            }

            panelBorder();
        } finally {
            HudTransform.pop();
        }
    }

    private static CustomFontRenderer font(HudModule hud) {
        return FontUtils.getFont(HudModule.customFont.getValue() ? "focus" : "mc", 18, (float) HudModule.scale());
    }

    private static String formatDuration(long totalSeconds) {
        long hours = totalSeconds / 3600L;
        long minutes = totalSeconds % 3600L / 60L;
        long seconds = totalSeconds % 60L;

        if (hours > 0L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
        }

        return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
    }
}