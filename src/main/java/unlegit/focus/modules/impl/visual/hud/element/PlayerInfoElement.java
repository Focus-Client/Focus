package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.Focus;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiClip;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.player.AntiBotModule;
import unlegit.focus.modules.impl.visual.HackerDetectorModule;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.DraggableHudElement;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudPanel;
import unlegit.focus.modules.impl.visual.hud.HudText;
import unlegit.focus.modules.impl.visual.hud.HudTransform;
import unlegit.focus.utilities.impl.hypixel.HypixelApi;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class PlayerInfoElement extends DraggableHudElement implements HudPanel {

    public static final String COMPONENT_KEY = "PlayerInfo";

    private static final int HEADER_HEIGHT = 12;
    private static final int ROW_HEIGHT = 11;
    private static final int HEAD_SIZE = 9;
    private static final int HEAD_GAP = 4;
    private static final int LEVEL_GAP = 2;
    private static final int TAG_GAP = 2;
    private static final int PADDING = 2;
    private static final int COLUMN_GAP = 4;
    private static final int PANEL_WIDTH = 140;
    private static final int MIN_PLAYER_TEXT = 28;
    private static final int MIN_COLUMN_WIDTH = 12;
    private static final int MAX_VISIBLE_ROWS = 15;
    private static final int DISTANCE_SORT_THRESHOLD = 20;
    private static final int MAX_COLUMNS = 9;
    private static final int MAX_PENDING = 64;
    private static final int MAX_LOCAL_STATS = 512;
    private static final int MAX_CHAT_LENGTH = 160;
    private static final int SHORT_NAME_LENGTH = 3;
    private static final int HIGH_BOUNTY = 1000;
    private static final int FAR_DISTANCE = 128;
    private static final int MAX_BOUNTY = 1_000_000_000;
    private static final double HIGH_RATIO = 3.0D;
    private static final long REFRESH_MILLIS = 250L;
    private static final float ROW_SCALE = 0.78F;
    private static final float TAG_SCALE = 0.52F;
    private static final float NAME_BRIGHTNESS = 1.8F;

    private static final int STAT_KILLS = 0;
    private static final int STAT_DEATHS = 1;
    private static final int STAT_FINAL_KILLS = 2;
    private static final int STAT_FINAL_DEATHS = 3;

    private static final int TINT_NONE = 0;
    private static final int TINT_RED = 1;
    private static final int TINT_BLUE = 2;
    private static final int RED_RGB = 0x96282D;
    private static final int BLUE_RGB = 0x2D3C96;

    private static final int COLOR_WHITE = Color.WHITE.getRGB();
    private static final int COLOR_DIM = new Color(140, 140, 140).getRGB();
    private static final int COLOR_VALUE = new Color(200, 200, 200).getRGB();
    private static final int COLOR_GOLD = new Color(255, 170, 0).getRGB();
    private static final int COLOR_PING_HIGH = new Color(255, 85, 85).getRGB();
    private static final int COLOR_PING_MID = new Color(255, 140, 140).getRGB();
    private static final int COLOR_HACKER = Color.RED.getRGB();
    private static final int NAME_RED = brighten(RED_RGB, NAME_BRIGHTNESS);
    private static final int NAME_BLUE = brighten(BLUE_RGB, NAME_BRIGHTNESS);

    private static final String ELLIPSIS = "..";
    private static final String[] RANK_TAGS = {"[MVP++]", "[MVP+]", "[YOUTUBE]", "[ADMIN]", "[MOD]", "[HELPER]"};
    private static final String[] PIT_KILL_PREFIXES = {"KILL!", "MULTI KILL!", "DOUBLE KILL!", "TRIPLE KILL!"};
    private static final String[] DEATH_MESSAGES = {
            "killed by", "void by", "slain by", "void while escaping", "was killed with magic while fighting",
            "couldn't fly while escaping", "fell to their death while escaping"
    };

    private static final Pattern TAB_BOUNTY = Pattern.compile("\u00a76\u00a7l\\s*([\\d,]+)");
    private static final Pattern BOUNTY_PLACED = Pattern.compile("(?i)bounty.*?(\\d[\\d,]*)\\s*g.*?\\bon\\b\\s+(?:\\[[^\\]]*\\]\\s*)*(\\w{1,16})");
    private static final String BOUNTY_CLAIMED = "bounty claimed";
    private static final String KILL_TARGET_MARKER = " on ";
    private static final String FINAL_KILL = "final kill";

    private enum Game {
        NONE, BEDWARS, SKYWARS, PIT
    }

    private enum Column {
        PLAYERS("Players"), DIST("Dist"), HP("HP"), KILLS("K"), KD("K/D"), WS("WS"), FKD("FK/D"),
        TKD("TK/D"), WL("W/L"), BOUNTY("Bounty"), PING("Ping"), ONLINE("Time");

        private final String title;

        Column(String title) {
            this.title = title;
        }
    }

    private static final Column[] BASE_COLUMNS = {Column.PLAYERS, Column.DIST, Column.HP, Column.PING};
    private static final Column[] BEDWARS_COLUMNS = {Column.PLAYERS, Column.DIST, Column.HP, Column.KD, Column.WS, Column.FKD, Column.WL, Column.PING, Column.ONLINE};
    private static final Column[] BEDWARS_LOCAL_COLUMNS = {Column.PLAYERS, Column.DIST, Column.HP, Column.KD, Column.PING};
    private static final Column[] SKYWARS_COLUMNS = {Column.PLAYERS, Column.DIST, Column.HP, Column.KILLS, Column.TKD, Column.WL, Column.PING, Column.ONLINE};
    private static final Column[] SKYWARS_LOCAL_COLUMNS = {Column.PLAYERS, Column.DIST, Column.HP, Column.KILLS, Column.TKD, Column.PING};
    private static final Column[] PIT_COLUMNS = {Column.PLAYERS, Column.DIST, Column.HP, Column.BOUNTY, Column.PING};

    private static final class Row {
        private ResourceLocation skin;
        private int entityId = -1;
        private String name = "";
        private String level;
        private int nameColor = COLOR_WHITE;
        private boolean hacker;
        private boolean self;
        private boolean targeted;
        private int tint;
        private final String[] cells = new String[MAX_COLUMNS];
        private final int[] colors = new int[MAX_COLUMNS];
    }

    private final List<Row> pool = new ArrayList<>();
    private final List<NetworkPlayerInfo> scratch = new ArrayList<>();
    private final Map<String, EntityPlayer> loaded = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, int[]> counts = new LinkedHashMap<String, int[]>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, int[]> eldest) {
            return size() > MAX_LOCAL_STATS;
        }
    };
    private final Map<String, Integer> bounties = new HashMap<>();
    private final BlockingQueue<String> pending = new LinkedBlockingQueue<>(MAX_PENDING);
    private final int[] columnWidths = new int[MAX_COLUMNS];
    private final int[] desiredWidths = new int[MAX_COLUMNS];
    private final Comparator<NetworkPlayerInfo> ordering = this::compare;

    private Column[] columns = BASE_COLUMNS;
    private int rowCount;
    private int playerCount;
    private double scroll;
    private double scrollTarget;
    private long lastScrollFrame;
    private long lastRefresh;
    private boolean sortByDistance;
    private String selfName = "";
    private String cachedUser = "";
    private String[] userChars = new String[0];

    public PlayerInfoElement() {
        super(COMPONENT_KEY, 8.0D, new ScaledResolution(mc).getScaledHeight() / 3.0D,
                PANEL_WIDTH, HEADER_HEIGHT, HEADER_HEIGHT);
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.playerInfo.getValue();
    }

    @Override
    public void render(HudContext context) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.getNetHandler() == null) {
            hide();
            return;
        }

        CustomFontRenderer font = context.font(ROW_SCALE);
        CustomFontRenderer small = context.font(TAG_SCALE);
        long now = System.currentTimeMillis();

        if (now - lastRefresh >= REFRESH_MILLIS) {
            lastRefresh = now;
            refresh(font, small);
        }

        if (rowCount == 0) {
            hide();
            return;
        }

        int visibleRows = Math.min(rowCount, MAX_VISIBLE_ROWS);
        int bodyHeight = visibleRows * ROW_HEIGHT;
        int width = PANEL_WIDTH;
        int height = HEADER_HEIGHT + bodyHeight;
        int accentFrom = GuiAccent.accentDarker().getRGB();
        int accentTo = GuiAccent.accentDarkest().getRGB();
        int alpha = BgColors.MAIN.getRGB() & 0xFF000000;
        EntityPlayer target = KillAuraModule.target != null && KillAuraModule.target instanceof EntityPlayer ? (EntityPlayer) KillAuraModule.target : null;

        setSize(width, height);

        updateScroll();

        HudTransform.push(getX(), getY(), HudModule.scale());

        try {
            panelHeader(width, getHeaderHeight(), accentFrom, accentTo);
            drawHeader(font);

            GuiClip.beginLocal(getX(), getY(), 0.0D, HEADER_HEIGHT, width, bodyHeight, HudModule.scale());

            try {
                int first = Math.max(0, (int) Math.floor(scroll / ROW_HEIGHT));
                int last = Math.min(rowCount - 1, first + visibleRows);

                for (int i = first; i <= last; i++) {
                    Row row = pool.get(i);
                    double y = HEADER_HEIGHT + i * (double) ROW_HEIGHT - scroll;
                    row.targeted = row.entityId != -1 && target != null && target.getEntityId() == row.entityId;

                    if (row.targeted) {
                        HudTransform.push(0.0D, y);
                        panelHeader(width, ROW_HEIGHT, accentFrom, accentTo);
                        HudTransform.pop();
                    } else {
                        Gui.drawRect(0, y, width, y + ROW_HEIGHT, rowBackground(row.tint, alpha));
                    }

                    drawRow(row, y, font, small, accentFrom, accentTo);
                }
            } finally {
                GuiClip.end();
            }

            panelBorder();
        } finally {
            HudTransform.pop();
        }
    }

    @Override
    public void reset() {
        clearState();
        hide();
    }

    @Override
    public void disable() {
        hide();
    }

    @Override
    public void onWorldJoin(WorldJoinEvent event) {
        clearState();
    }

    @Override
    public void onServerPacket(ServerPacketEvent event) {
        Packet<?> packet = event.getPacket();

        if (packet instanceof S02PacketChat chatPacket && chatPacket.getType() != 2 && chatPacket.getChatComponent() != null) {
            String message = chatPacket.getChatComponent().getUnformattedText();

            if (message != null && message.length() < MAX_CHAT_LENGTH) {
                pending.offer(message);
            }
        }
    }

    @Override
    public void onPlayerKill(PlayerKillEvent event) {
        if (mc.thePlayer != null) {
            bump(mc.thePlayer.getName(), STAT_KILLS);
        }
    }

    private void clearState() {
        bounties.clear();
        pending.clear();
        rowCount = 0;
        playerCount = 0;
        scroll = 0.0D;
        scrollTarget = 0.0D;
        lastScrollFrame = 0L;
        lastRefresh = 0L;
    }

    @Override
    public void onScroll(int mouseX, int mouseY, int wheelDelta) {
        if (wheelDelta == 0 || maxScroll() <= 0.0D || !hovered(mouseX, mouseY)) {
            return;
        }

        scrollTarget = Math.max(0.0D, Math.min(maxScroll(),
                scrollTarget - Math.signum(wheelDelta) * GuiMetrics.SCROLL_STEP));
    }

    private boolean hovered(int mouseX, int mouseY) {
        double scale = HudModule.scale();
        double width = getWidth() * scale;
        double height = getHeight() * scale;

        return width > 0.0D && height > 0.0D
                && mouseX >= getX() && mouseX <= getX() + width
                && mouseY >= getY() && mouseY <= getY() + height;
    }

    private void updateScroll() {
        long now = System.nanoTime();
        double delta = lastScrollFrame == 0L ? 0.016D
                : Math.min((now - lastScrollFrame) / 1_000_000_000.0D, 0.1D);
        lastScrollFrame = now;

        scrollTarget = Math.max(0.0D, Math.min(maxScroll(), scrollTarget));

        double factor = 1.0D - Math.exp(-GuiMetrics.SCROLL_SPEED * delta);
        scroll += (scrollTarget - scroll) * factor;

        if (Math.abs(scrollTarget - scroll) < 0.001D) {
            scroll = scrollTarget;
        }
    }

    private double maxScroll() {
        return Math.max(0, rowCount - Math.min(rowCount, MAX_VISIBLE_ROWS)) * (double) ROW_HEIGHT;
    }

    private void hide() {
        setSize(0.0D, 0.0D);
    }

    private static int rowBackground(int tint, int alpha) {
        return switch (tint) {
            case TINT_BLUE -> alpha | BLUE_RGB;
            case TINT_RED -> alpha | RED_RGB;
            default -> BgColors.MAIN.getRGB();
        };
    }

    private static int nameColorFor(int tint) {
        return switch (tint) {
            case TINT_BLUE -> NAME_BLUE;
            case TINT_RED -> NAME_RED;
            default -> COLOR_WHITE;
        };
    }

    private static int brighten(int rgb, float factor) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor));
        int b = Math.min(255, Math.round((rgb & 0xFF) * factor));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void drawHeader(CustomFontRenderer font) {
        float y = (HEADER_HEIGHT - font.getHeight()) / 2.0F;
        float x = PADDING;

        for (int c = 0; c < columns.length; c++) {
            float colWidth = columnWidths[c];
            String title = HudText.fit(font, columns[c].title, colWidth, ELLIPSIS);
            float titleX = x + (colWidth - font.getStringWidthF(title)) / 2.0F;
            font.drawStringWithShadow(title, titleX, y, COLOR_WHITE);
            x += colWidth;
        }
    }

    private void drawRow(Row row, double y, CustomFontRenderer font, CustomFontRenderer small, int accentFrom, int accentTo) {
        float textY = (float) (y + (ROW_HEIGHT - font.getHeight()) / 2.0F);
        float x = PADDING;
        String userTag = moe.fudge.social.presence.PresenceBridge.username(row.name);
        if (row.self && (userTag == null || userTag.isEmpty())) userTag = Focus.USERNAME;
        int nameColor = row.hacker ? row.nameColor : row.targeted ? COLOR_WHITE : row.nameColor;

        for (int c = 0; c < columns.length; c++) {
            float colWidth = columnWidths[c];

            if (columns[c] == Column.PLAYERS) {
                drawHead(row.skin, x, (float) (y + (ROW_HEIGHT - HEAD_SIZE) / 2.0F));

                float colEnd = x + colWidth - PADDING;
                float cursor = x + HEAD_SIZE + HEAD_GAP;

                if (row.level != null) {
                    String level = HudText.fit(font, row.level, Math.max(0.0F, colEnd - cursor), ELLIPSIS);
                    font.drawStringWithShadow(level, cursor, textY, COLOR_DIM);
                    cursor += font.getStringWidthF(level) + LEVEL_GAP;
                }

                float tagWidth = userTag == null ? 0.0F : TAG_GAP + small.getStringWidthF(userTag);
                String nameText = HudText.fit(font, row.name, Math.max(0.0F, colEnd - cursor - tagWidth), ELLIPSIS);
                font.drawStringWithShadow(nameText, cursor, textY, nameColor);

                if (userTag != null) {
                    float tagX = cursor + font.getStringWidthF(nameText) + TAG_GAP;

                    if (tagX + small.getStringWidthF(userTag) <= colEnd) {
                        float tagY = textY + font.getHeight() - small.getHeight() - 0.5F;
                        drawUserTag(small, userTag, tagX, tagY, accentFrom, accentTo);
                    }
                }
            } else if (!row.cells[c].isEmpty()) {
                String cellText = HudText.fit(font, row.cells[c], Math.max(0.0F, colWidth - PADDING), ELLIPSIS);
                float cellX = x + (colWidth - font.getStringWidthF(cellText)) / 2.0F;
                font.drawStringWithShadow(cellText, cellX, textY, row.colors[c]);
            }

            x += colWidth;
        }
    }

    private void drawHead(ResourceLocation skin, float x, float y) {
        if (skin == null) {
            return;
        }

        int drawX = Math.round(x);
        int drawY = Math.round(y);

        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, FadeComponent.multiplier());
        mc.getTextureManager().bindTexture(skin);
        Gui.drawScaledCustomSizeModalRect(drawX, drawY, 8.0F, 8.0F, 8, 8, HEAD_SIZE, HEAD_SIZE, 64.0F, 64.0F);
        Gui.drawScaledCustomSizeModalRect(drawX, drawY, 40.0F, 8.0F, 8, 8, HEAD_SIZE, HEAD_SIZE, 64.0F, 64.0F);
    }

    private void drawUserTag(CustomFontRenderer small, String user, float x, float y, int from, int to) {
        if (user == null || user.isEmpty()) {
            return;
        }

        if (!user.equals(cachedUser)) {
            cachedUser = user;
            userChars = new String[user.length()];

            for (int i = 0; i < userChars.length; i++) {
                userChars[i] = String.valueOf(user.charAt(i));
            }
        }

        float cursor = x;

        for (int i = 0; i < userChars.length; i++) {
            float t = userChars.length == 1 ? 0.0F : i / (float) (userChars.length - 1);
            small.drawStringWithShadow(userChars[i], cursor, y, lerp(from, to, t));
            cursor += small.getStringWidthF(userChars[i]);
        }
    }

    private static int lerp(int from, int to, float t) {
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void refresh(CustomFontRenderer font, CustomFontRenderer small) {
        String ip = serverIp();
        boolean onHypixel = ip != null && isHypixelNetwork(ip);
        boolean realHypixel = onHypixel && ip.contains("hypixel.net");
        Game game = onHypixel ? detectGame() : Game.NONE;

        if (onHypixel && !realHypixel && game != Game.PIT) {
            game = Game.NONE;
        }

        boolean useApi = realHypixel && HudModule.playerInfoHypixel.getValue() && (game == Game.BEDWARS || game == Game.SKYWARS);

        columns = columnsFor(game, useApi);
        selfName = mc.thePlayer.getName();

        scratch.clear();
        names.clear();
        loaded.clear();

        for (EntityPlayer player : mc.theWorld.playerEntities) {
            loaded.put(player.getName(), player);
        }

        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            UUID id = info.getGameProfile().getId();
            String name = info.getGameProfile().getName();

            if (name == null || name.isEmpty() || onHypixel && id != null && id.version() != 4 || AntiBotModule.isBot(loaded.get(name))) {
                continue;
            }

            scratch.add(info);
            names.put(name.toLowerCase(Locale.ROOT), name);

            String formattedTabName = mc.ingameGUI.getTabList().getPlayerName(info);

            if (formattedTabName != null) {
                String plainTabName = EnumChatFormatting.getTextWithoutFormattingCodes(formattedTabName);

                if (plainTabName != null) {
                    String trimmed = plainTabName.trim();

                    if (!trimmed.isEmpty()) {
                        names.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
                    }
                }
            }

            if (useApi) {
                HypixelApi.request(id);
            }

            if (game == Game.PIT) {
                readTabBounty(name, formattedTabName);
            }
        }

        drainChat(game);

        sortByDistance = game == Game.PIT || scratch.size() > DISTANCE_SORT_THRESHOLD;
        scratch.sort(ordering);

        playerCount = scratch.size();
        rowCount = playerCount;

        scroll = Math.max(0.0D, Math.min(maxScroll(), scroll));
        scrollTarget = Math.max(0.0D, Math.min(maxScroll(), scrollTarget));

        while (pool.size() < rowCount) {
            pool.add(new Row());
        }

        for (int i = 0; i < rowCount; i++) {
            fillRow(pool.get(i), scratch.get(i), game, useApi);
        }

        measure(font, small);
    }

    private static Column[] columnsFor(Game game, boolean useApi) {
        return switch (game) {
            case BEDWARS -> useApi ? BEDWARS_COLUMNS : BEDWARS_LOCAL_COLUMNS;
            case SKYWARS -> useApi ? SKYWARS_COLUMNS : SKYWARS_LOCAL_COLUMNS;
            case PIT -> PIT_COLUMNS;
            default -> BASE_COLUMNS;
        };
    }

    private int compare(NetworkPlayerInfo a, NetworkPlayerInfo b) {
        String nameA = a.getGameProfile().getName();
        String nameB = b.getGameProfile().getName();
        boolean selfA = nameA.equals(selfName);
        boolean selfB = nameB.equals(selfName);

        if (selfA != selfB) {
            return selfA ? -1 : 1;
        }

        int bountyA = bounties.getOrDefault(nameA, 0);
        int bountyB = bounties.getOrDefault(nameB, 0);

        if (bountyA != bountyB) {
            return Integer.compare(bountyB, bountyA);
        }

        if (sortByDistance) {
            int byDistance = Double.compare(distanceOf(nameA), distanceOf(nameB));

            if (byDistance != 0) {
                return byDistance;
            }
        }

        return nameA.compareToIgnoreCase(nameB);
    }

    private double distanceOf(String name) {
        EntityPlayer player = loaded.get(name);
        return player == null ? Double.MAX_VALUE : mc.thePlayer.getDistanceToEntity(player);
    }

    private void fillRow(Row row, NetworkPlayerInfo info, Game game, boolean useApi) {
        String name = info.getGameProfile().getName();
        String formatted = mc.ingameGUI.getTabList().getPlayerName(info);
        String plain = formatted == null ? "" : EnumChatFormatting.getTextWithoutFormattingCodes(formatted);
        EntityPlayer entity = loaded.get(name);
        HypixelApi.Stats stats = useApi ? HypixelApi.get(info.getGameProfile().getId()) : null;
        boolean hasStats = stats != null;
        int[] session = counts.get(name);
        int kills = session == null ? 0 : session[STAT_KILLS];
        int deaths = session == null ? 0 : session[STAT_DEATHS];
        int finalKills = session == null ? 0 : session[STAT_FINAL_KILLS];
        int finalDeaths = session == null ? 0 : session[STAT_FINAL_DEATHS];
        int bounty = bounties.getOrDefault(name, 0);
        double distance = entity == null ? -1.0D : mc.thePlayer.getDistanceToEntity(entity);
        boolean far = entity == null || distance > FAR_DISTANCE;
        boolean hot = false;

        row.skin = info.getLocationSkin();
        row.entityId = entity == null ? -1 : entity.getEntityId();
        row.name = name;
        row.self = name.equals(selfName);
        row.hacker = entity != null && HackerDetectorModule.isFlagged(entity);
        row.level = null;
        Arrays.fill(row.cells, "");
        Arrays.fill(row.colors, COLOR_VALUE);

        if (hasStats) {
            if (game == Game.BEDWARS && stats.bwLevel > 0) {
                row.level = String.valueOf(stats.bwLevel);
            } else if (game == Game.SKYWARS && stats.swLevel > 0) {
                row.level = String.valueOf(stats.swLevel);
            }
        }

        for (int c = 0; c < columns.length; c++) {
            switch (columns[c]) {
                case DIST -> {
                    row.cells[c] = entity == null ? "?" : Math.round(distance) + "m";
                    row.colors[c] = far ? COLOR_DIM : COLOR_VALUE;
                }
                case HP -> {
                    row.cells[c] = entity == null ? "?" : Math.round((entity.getHealth() + entity.getAbsorptionAmount()) / entity.getMaxHealth() * 100.0F) + "%";
                    row.colors[c] = far ? COLOR_DIM : COLOR_VALUE;
                }
                case KILLS -> row.cells[c] = kills > 0 ? String.valueOf(kills) : "";
                case KD -> hot |= applyRatio(row, c, combined(hasStats, hasStats ? stats.bwKills : 0, hasStats ? stats.bwDeaths : 0, kills, deaths));
                case FKD -> hot |= applyRatio(row, c, combined(hasStats, hasStats ? stats.bwFinalKills : 0, hasStats ? stats.bwFinalDeaths : 0, finalKills, finalDeaths));
                case TKD -> hot |= applyRatio(row, c, combined(hasStats, hasStats ? stats.swKills : 0, hasStats ? stats.swDeaths : 0, kills, deaths));
                case WL -> {
                    if (hasStats) {
                        double value = game == Game.BEDWARS ? ratio(stats.bwWins, stats.bwLosses) : ratio(stats.swWins, stats.swLosses);
                        row.cells[c] = format(value);
                    }
                }
                case WS -> row.cells[c] = hasStats && stats.bwWinstreak >= 0 ? String.valueOf(stats.bwWinstreak) : "";
                case BOUNTY -> {
                    row.cells[c] = bounty > 0 ? String.format(Locale.ROOT, "%,d", bounty) : "";
                    row.colors[c] = COLOR_GOLD;
                }
                case PING -> {
                    int ping = resolvePing(info);
                    row.cells[c] = String.valueOf(ping);
                    row.colors[c] = ping >= 100 ? COLOR_PING_HIGH : ping >= 75 ? COLOR_PING_MID : COLOR_VALUE;
                }
                case ONLINE -> row.cells[c] = hasStats && stats.loginMillis > 0L
                        ? formatDuration(Math.max(0L, (System.currentTimeMillis() - stats.loginMillis) / 1000L))
                        : "";
                default -> {
                }
            }
        }

        boolean special = hasStats && stats.special || name.length() <= SHORT_NAME_LENGTH || hasSpecialRank(plain);
        row.tint = row.hacker ? TINT_NONE : special ? TINT_BLUE : hot || bounty >= HIGH_BOUNTY ? TINT_RED : TINT_NONE;
        row.nameColor = row.hacker ? COLOR_HACKER : nameColorFor(row.tint);
    }

    private static int resolvePing(NetworkPlayerInfo info) {
        int ping = info.getResponseTime();

        if (ping > 1) {
            return ping;
        }

        return mc.getCurrentServerData() != null && mc.getCurrentServerData().pingToServer > 0
                ? (int) mc.getCurrentServerData().pingToServer
                : 50;
    }

    private static double combined(boolean hasStats, int apiNumerator, int apiDenominator, int numerator, int denominator) {
        if (hasStats) {
            return ratio(apiNumerator, apiDenominator);
        }

        return numerator + denominator > 0 ? ratio(numerator, denominator) : -1.0D;
    }

    private static boolean applyRatio(Row row, int column, double value) {
        if (value < 0.0D) {
            return false;
        }

        boolean high = value >= HIGH_RATIO;
        row.cells[column] = format(value);
        row.colors[column] = high ? COLOR_GOLD : COLOR_VALUE;
        return high;
    }

    private void measure(CustomFontRenderer font, CustomFontRenderer small) {
        int available = PANEL_WIDTH - PADDING * 2;
        int count = columns.length;
        int playersIndex = -1;
        int totalDesired = 0;
        for (int c = 0; c < count; c++) {
            int widest = font.getStringWidth(columns[c].title);

            if (columns[c] == Column.PLAYERS) {
                playersIndex = c;
                widest += HEAD_SIZE + HEAD_GAP;

                for (int i = 0; i < rowCount; i++) {
                    Row row = pool.get(i);
                    int width = HEAD_SIZE + HEAD_GAP + font.getStringWidth(row.name);

                    if (row.level != null) {
                        width += font.getStringWidth(row.level) + LEVEL_GAP;
                    }

                    String userTag = moe.fudge.social.presence.PresenceBridge.username(row.name);
                    if (row.self && (userTag == null || userTag.isEmpty())) userTag = Focus.USERNAME;
                    if (userTag != null) width += TAG_GAP + small.getStringWidth(userTag);

                    widest = Math.max(widest, width);
                }

                desiredWidths[c] = widest;
            } else {
                for (int i = 0; i < rowCount; i++) {
                    widest = Math.max(widest, font.getStringWidth(pool.get(i).cells[c]));
                }

                desiredWidths[c] = widest + COLUMN_GAP;
            }

            totalDesired += desiredWidths[c];
        }

        if (totalDesired <= available) {
            int extra = available - totalDesired;

            for (int c = 0; c < count; c++) {
                columnWidths[c] = desiredWidths[c] + (c == playersIndex ? extra : 0);
            }

            return;
        }

        int otherWidth = 0;

        for (int c = 0; c < count; c++) {
            if (c != playersIndex) {
                columnWidths[c] = desiredWidths[c];
                otherWidth += desiredWidths[c];
            }
        }

        if (playersIndex < 0) {
            return;
        }

        int minPlayers = HEAD_SIZE + HEAD_GAP + MIN_PLAYER_TEXT;

        if (otherWidth + minPlayers <= available) {
            columnWidths[playersIndex] = available - otherWidth;
            return;
        }

        float scale = (float) (available - minPlayers) / Math.max(1, otherWidth);
        int used = 0;

        for (int c = 0; c < count; c++) {
            if (c != playersIndex) {
                columnWidths[c] = Math.max(MIN_COLUMN_WIDTH, Math.round(desiredWidths[c] * scale));
                used += columnWidths[c];
            }
        }

        columnWidths[playersIndex] = Math.max(0, available - used);
    }

    private void drainChat(Game game) {
        String message;

        while ((message = pending.poll()) != null) {
            if (game == Game.PIT) {
                handleBounty(message);
            } else {
                handleKill(message);
            }
        }
    }

    private void handleKill(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        int index = -1;
        String phrase = null;

        for (String candidate : DEATH_MESSAGES) {
            int found = lower.indexOf(candidate);

            if (found >= 0 && (index < 0 || found < index)) {
                index = found;
                phrase = candidate;
            }
        }

        if (index < 0) {
            return;
        }

        String victim = playerName(message.substring(0, index), true);
        String killer = playerName(message.substring(index + phrase.length()), false);

        if (victim == null) {
            return;
        }

        boolean finalKill = lower.contains(FINAL_KILL);
        bump(victim, STAT_DEATHS);

        if (finalKill) {
            bump(victim, STAT_FINAL_DEATHS);
        }

        if (killer == null) {
            return;
        }

        if (!killer.equalsIgnoreCase(selfName())) {
            bump(killer, STAT_KILLS);
        }

        if (finalKill) {
            bump(killer, STAT_FINAL_KILLS);
        }
    }

    private String playerName(String text, boolean reverse) {
        String[] tokens = text.split("\\s+");

        for (int i = 0; i < tokens.length; i++) {
            String candidate = cleanToken(tokens[reverse ? tokens.length - 1 - i : i]);

            if (candidate.isEmpty()) {
                continue;
            }

            if (candidate.equalsIgnoreCase("you")) {
                return selfName();
            }

            if (containsName(candidate)) {
                return resolveName(candidate);
            }
        }

        return null;
    }

    private String selfName() {
        return mc.thePlayer != null ? mc.thePlayer.getName() : selfName;
    }

    private boolean containsName(String candidate) {
        return names.containsKey(candidate.toLowerCase(Locale.ROOT));
    }

    private String resolveName(String candidate) {
        return names.getOrDefault(candidate.toLowerCase(Locale.ROOT), candidate);
    }

    private void handleBounty(String message) {
        if (message.toLowerCase(Locale.ROOT).contains(BOUNTY_CLAIMED)) {
            String[] tokens = message.split(" ");

            for (int i = tokens.length - 1; i >= 0; i--) {
                String candidate = cleanToken(tokens[i]);

                if (containsName(candidate)) {
                    bounties.remove(resolveName(candidate));
                    return;
                }
            }

            return;
        }

        if (isPitKillLine(message)) {
            String[] tokens = message.substring(message.indexOf(KILL_TARGET_MARKER) + KILL_TARGET_MARKER.length()).split(" ");

            for (String token : tokens) {
                String candidate = cleanToken(token);

                if (containsName(candidate)) {
                    bounties.remove(resolveName(candidate));
                    return;
                }
            }

            return;
        }

        Matcher matcher = BOUNTY_PLACED.matcher(message);

        if (matcher.find() && containsName(matcher.group(2))) {
            int amount = parseAmount(matcher.group(1));

            if (amount > 0) {
                bounties.put(resolveName(matcher.group(2)), amount);
            }
        }
    }

    private static boolean isPitKillLine(String message) {
        if (!message.contains(KILL_TARGET_MARKER)) {
            return false;
        }

        for (String prefix : PIT_KILL_PREFIXES) {
            if (message.startsWith(prefix)) {
                return true;
            }
        }

        return false;
    }

    private void readTabBounty(String name, String formatted) {
        if (formatted == null) {
            return;
        }

        Matcher matcher = TAB_BOUNTY.matcher(formatted);

        if (matcher.find()) {
            int amount = parseAmount(matcher.group(1));

            if (amount > 0) {
                bounties.put(name, amount);
            }
        }
    }

    private void bump(String name, int index) {
        counts.computeIfAbsent(name, key -> new int[4])[index]++;
    }

    private static int parseAmount(String raw) {
        long value = 0L;

        for (int i = 0; i < raw.length(); i++) {
            char character = raw.charAt(i);

            if (character >= '0' && character <= '9') {
                value = value * 10L + (character - '0');

                if (value > MAX_BOUNTY) {
                    return 0;
                }
            }
        }

        return (int) value;
    }

    private static String cleanToken(String token) {
        int start = 0;
        int end = token.length();

        while (start < end && !isWordChar(token.charAt(start))) {
            start++;
        }

        while (end > start && !isWordChar(token.charAt(end - 1))) {
            end--;
        }

        String cleaned = token.substring(start, end);
        return cleaned.endsWith("'s") ? cleaned.substring(0, cleaned.length() - 2) : cleaned;
    }

    private static boolean isWordChar(char character) {
        return Character.isLetterOrDigit(character) || character == '_';
    }

    private static boolean hasSpecialRank(String plain) {
        for (String tag : RANK_TAGS) {
            if (plain.contains(tag)) {
                return true;
            }
        }

        return false;
    }

    private static double ratio(int numerator, int denominator) {
        return denominator <= 0 ? numerator : (double) numerator / denominator;
    }

    private static String format(double value) {
        return String.valueOf(Math.round(value * 100.0D) / 100.0D);
    }

    private static String formatDuration(long totalSeconds) {
        return totalSeconds / 60 + "m " + totalSeconds % 60 + "s";
    }

    private static String serverIp() {
        if (mc.getCurrentServerData() == null || mc.getCurrentServerData().serverIP == null) {
            return null;
        }

        return mc.getCurrentServerData().serverIP.toLowerCase(Locale.ROOT);
    }

    private static boolean isHypixelNetwork(String ip) {
        return ip.contains("hypixel.net") || ip.contains("rewound.cc") || ip.contains("watchdogged.lol");
    }

    private Game detectGame() {
        ScoreObjective objective = mc.theWorld.getScoreboard().getObjectiveInDisplaySlot(1);

        if (objective == null || objective.getDisplayName() == null) {
            return Game.NONE;
        }

        String title = EnumChatFormatting.getTextWithoutFormattingCodes(objective.getDisplayName()).toLowerCase(Locale.ROOT);

        if (title.contains("bed wars") || title.contains("bedwars")) {
            return Game.BEDWARS;
        }

        if (title.contains("skywars")) {
            return Game.SKYWARS;
        }

        return title.contains("pit") ? Game.PIT : Game.NONE;
    }
}
