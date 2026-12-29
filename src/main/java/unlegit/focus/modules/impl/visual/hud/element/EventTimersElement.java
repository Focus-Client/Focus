package unlegit.focus.modules.impl.visual.hud.element;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.opengl.GL11;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.components.impl.GameComponent;
import unlegit.focus.components.impl.GameComponent.GameState;
import unlegit.focus.components.impl.RewoundModApiComponent;
import unlegit.focus.components.impl.RewoundModApiComponent.RewoundPitEvent;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.DraggableHudElement;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudPanel;
import unlegit.focus.modules.impl.visual.hud.HudText;
import unlegit.focus.modules.impl.visual.hud.HudTransform;
import unlegit.focus.utilities.impl.render.MinecraftAlphaUtils;

import java.awt.*;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;
import unlegit.focus.utilities.impl.render.Render2DUtils;

public final class EventTimersElement extends DraggableHudElement implements HudPanel {

    public static final String COMPONENT_KEY = "EventTimers";

    private static final String TITLE = "Event Timers";
    private static final String TIMER_CHANNEL = "badlion:timers";
    private static final String PIT_EVENTS_URL = "https://raw.githubusercontent.com/BrookeAFK/brookeafk-api/main/events.js";
    private static final int HEADER_HEIGHT = 12;
    private static final int ROW_HEIGHT = 22;
    private static final int ICON_SIZE = 16;
    private static final int PADDING = 2;
    private static final int PANEL_WIDTH = 140;
    private static final int TIME_OFFSET = 11;
    private static final int MAX_PIT_ROWS = 3;
    private static final int PREVIEW_ROWS = 3;
    private static final int HTTP_TIMEOUT_MILLIS = 5000;
    private static final int PIT_CYCLE_SECONDS = 1430;
    private static final long SYNC_TOLERANCE_MILLIS = 2000L;
    private static final long MILLIS_PER_TICK = 50L;
    private static final long FETCH_INTERVAL_MILLIS = 20L * 60L * 1000L;
    private static final long FETCH_RETRY_MILLIS = 60L * 1000L;
    private static final int COLOR_WHITE = Color.WHITE.getRGB();
    private static final int COLOR_PASSED_LABEL = new Color(140, 140, 140).getRGB();
    private static final int COLOR_PASSED_TIME = new Color(110, 110, 110).getRGB();
    private static final int COLOR_TIME = new Color(190, 190, 190).getRGB();
    private static final Pattern SCOREBOARD_TIME_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})");

    private static final String[] START_PHRASES = {
            "protect your bed and destroy the enemy beds",
            "cages opened"
    };
    private static final String[] ELAPSED_EXCLUSIONS = {
            "left", "until", "next", "refill", "starting"
    };

    private record TimerEntry(String label, ItemStack icon, int atSeconds, boolean repeating) {
    }

    private record TimerRow(String label, ItemStack icon, long remainingSeconds, boolean passed) {
    }

    private record TimerType(String label, ItemStack icon) {
    }

    private record PitEvent(String name, long timestamp) {
    }

    private record ServerTimer(String label, ItemStack icon, int ticks, long receivedAt) {

        long remainingSeconds(long now) {
            return Math.max(0L, (ticks * MILLIS_PER_TICK - (now - receivedAt)) / 1000L);
        }
    }

    private static final List<TimerEntry> BEDWARS_TIMERS = List.of(
            timer("Diamond II", Items.diamond, 5 * 60 + 22, false),
            timer("Emerald II", Items.emerald, 11 * 60 + 22, false),
            timer("Diamond III", Items.diamond, 17 * 60 + 22, false),
            timer("Emerald III", Items.emerald, 23 * 60 + 22, false),
            timer("Bed gone", Items.bed, 29 * 60 + 22, false),
            timer("Sudden Death", Item.getItemFromBlock(Blocks.obsidian), 39 * 60 + 22, false),
            timer("Game End", Item.getItemFromBlock(Blocks.bedrock), 49 * 60 + 22, false));

    private static final Map<Integer, TimerType> BEDWARS_SERVER_TYPES = Map.of(
            1, new TimerType("Diamond II", new ItemStack(Items.diamond)),
            2, new TimerType("Emerald II", new ItemStack(Items.emerald)),
            3, new TimerType("Diamond III", new ItemStack(Items.diamond)),
            4, new TimerType("Emerald III", new ItemStack(Items.emerald)),
            5, new TimerType("Bed Gone", new ItemStack(Items.bed)),
            6, new TimerType("Sudden Death", new ItemStack(Item.getItemFromBlock(Blocks.dragon_egg))),
            7, new TimerType("More Dragons", new ItemStack(Item.getItemFromBlock(Blocks.bedrock))),
            8, new TimerType("Game End", new ItemStack(Item.getItemFromBlock(Blocks.bedrock))));

    private static final List<TimerEntry> SKYWARS_STANDARD_TIMERS = skywarsTimers(180, 360);
    private static final List<TimerEntry> SKYWARS_MEGA_TIMERS = skywarsTimers(240, 480);

    private static final List<TimerEntry> PIT_TIMERS = List.of(
            timer("KOTL", Item.getItemFromBlock(Blocks.ladder), 6 * 60 + 50, true),
            timer("KOTH", Item.getItemFromBlock(Blocks.grass), 15 * 60 + 50, true),
            timer("Quick Maths", Items.gold_ingot, 23 * 60 + 50, true));

    private static final ItemStack PIT_DEFAULT_ICON = new ItemStack(Item.getItemFromBlock(Blocks.barrier));

    private static final Map<String, ItemStack> PIT_ICONS = Map.ofEntries(
            Map.entry("KOTH", new ItemStack(Item.getItemFromBlock(Blocks.beacon))),
            Map.entry("KOTL", new ItemStack(Item.getItemFromBlock(Blocks.ladder))),
            Map.entry("Spire", new ItemStack(Items.magma_cream)),
            Map.entry("Rage Pit", new ItemStack(Items.baked_potato)),
            Map.entry("Dragon Egg", new ItemStack(Item.getItemFromBlock(Blocks.dragon_egg))),
            Map.entry("Care Package", new ItemStack(Item.getItemFromBlock(Blocks.chest))),
            Map.entry("Team Deathmatch", new ItemStack(Items.diamond_sword)),
            Map.entry("Quick Maths", new ItemStack(Items.writable_book)),
            Map.entry("Auction", new ItemStack(Item.getItemFromBlock(Blocks.gold_block))),
            Map.entry("2x Rewards", new ItemStack(Items.emerald)),
            Map.entry("Giant Cake", new ItemStack(Items.cake)),
            Map.entry("Blockhead", new ItemStack(Item.getItemFromBlock(Blocks.brick_block))),
            Map.entry("Raffle", new ItemStack(Items.name_tag)),
            Map.entry("Squads", new ItemStack(Items.banner)),
            Map.entry("Beast", new ItemStack(Items.diamond_chestplate)),
            Map.entry("Robbery", new ItemStack(Items.gold_nugget)),
            Map.entry("All bounty", new ItemStack(Items.gold_ingot)),
            Map.entry("Pizza", new ItemStack(Items.bread)));

    private static final Map<String, String> PIT_EVENT_LABELS = Map.ofEntries(
            Map.entry("king-of-the-hill", "KOTH"),
            Map.entry("kotl", "KOTL"),
            Map.entry("king-of-the-ladder", "KOTL"),
            Map.entry("spire", "Spire"),
            Map.entry("rage-pit", "Rage Pit"),
            Map.entry("dragon-egg", "Dragon Egg"),
            Map.entry("care-package", "Care Package"),
            Map.entry("team-deathmatch", "Team Deathmatch"),
            Map.entry("team-death-match", "Team Deathmatch"),
            Map.entry("tdm", "Team Deathmatch"),
            Map.entry("quick-maths", "Quick Maths"),
            Map.entry("auction", "Auction"),
            Map.entry("2x-rewards", "2x Rewards"),
            Map.entry("double-rewards", "2x Rewards"),
            Map.entry("giant-cake", "Giant Cake"),
            Map.entry("blockhead", "Blockhead"),
            Map.entry("raffle", "Raffle"),
            Map.entry("squads", "Squads"),
            Map.entry("beast", "Beast"),
            Map.entry("robbery", "Robbery"),
            Map.entry("all-bounty", "All bounty"),
            Map.entry("pizza", "Pizza"));

    private final Map<Integer, ServerTimer> serverTimers = new ConcurrentSkipListMap<>();
    private static List<PitEvent> pitEventsCache = List.of();
    private static long nextFetchAt;
    private static final AtomicBoolean fetching = new AtomicBoolean();



    private long gameStartTime;
    private boolean gameStarted;

    public EventTimersElement() {
        super(COMPONENT_KEY,
                (new ScaledResolution(mc).getScaledWidth() - PANEL_WIDTH) / 2.0D,
                new ScaledResolution(mc).getScaledHeight() / 10.0D,
                PANEL_WIDTH, HEADER_HEIGHT + PADDING, HEADER_HEIGHT);
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.eventTimers.getValue();
    }

    @Override
    public void render(HudContext context) {
        drawEventTimers(context.hud());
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
        String message = null;

        if (packet instanceof S3FPacketCustomPayload payloadPacket) {
            handlePayload(payloadPacket);
            return;
        }

        if (packet instanceof S02PacketChat chatPacket && chatPacket.getChatComponent() != null) {
            message = chatPacket.getChatComponent().getUnformattedText();
        } else if (packet instanceof S45PacketTitle titlePacket && titlePacket.getMessage() != null) {
            message = titlePacket.getMessage().getUnformattedText();
        }

        if (message != null && !message.isBlank() && containsAny(message.toLowerCase(Locale.ROOT), START_PHRASES)) {
            startNow();
        }
    }

    private static TimerEntry timer(String label, Item item, int atSeconds, boolean repeating) {
        return new TimerEntry(label, new ItemStack(item), atSeconds, repeating);
    }

    private static List<TimerEntry> skywarsTimers(int firstRefill, int secondRefill) {
        Item chest = Item.getItemFromBlock(Blocks.chest);

        return List.of(
                timer("Chest Refill I", chest, firstRefill, false),
                timer("Chest Refill II", chest, secondRefill, false));
    }

    private void handlePayload(S3FPacketCustomPayload packet) {
        if (!TIMER_CHANNEL.equals(packet.getChannelName())) {
            return;
        }

        PacketBuffer buffer = packet.getBufferData();
        byte[] data = new byte[buffer.readableBytes()];
        int readerIndex = buffer.readerIndex();
        buffer.readBytes(data);
        buffer.readerIndex(readerIndex);

        String[] parts = new String(data, StandardCharsets.UTF_8).split("\\|", 2);

        if (parts.length < 2) {
            return;
        }

        try {
            handleTimerAction(parts[0], new JsonParser().parse(parts[1]).getAsJsonObject());
        } catch (RuntimeException ignored) {
        }
    }

    private void handleTimerAction(String action, JsonObject data) {
        switch (action) {
            case "ADD_TIMER" -> {
                int id = data.get("id").getAsInt();

                if (!serverTimers.containsKey(id)) {
                    serverTimers.put(id, parseTimer(data));
                }
            }
            case "UPDATE_TIMER" -> {
                int id = data.get("id").getAsInt();

                if (serverTimers.containsKey(id)) {
                    serverTimers.put(id, parseTimer(data));
                }
            }
            case "SYNC_TIMERS" -> {
                int id = data.get("id").getAsInt();
                int ticks = data.get("time").getAsInt();
                ServerTimer existing = serverTimers.get(id);
                TimerType type = BEDWARS_SERVER_TYPES.get(id);

                if (existing != null) {
                    serverTimers.put(id, new ServerTimer(existing.label(), existing.icon(), ticks, System.currentTimeMillis()));
                } else if (type != null) {
                    serverTimers.put(id, new ServerTimer(type.label(), type.icon(), ticks, System.currentTimeMillis()));
                }
            }
            case "REMOVE_TIMER" -> serverTimers.remove(data.get("id").getAsInt());
            case "REMOVE_ALL_TIMERS", "CHANGE_WORLD" -> serverTimers.clear();
            default -> {
            }
        }
    }

    private static ServerTimer parseTimer(JsonObject data) {
        String name = data.get("name").getAsString();
        int ticks = data.get("time").getAsInt();
        ItemStack icon = parseIcon(data);

        return new ServerTimer(name, icon, ticks, System.currentTimeMillis());
    }

    private static ItemStack parseIcon(JsonObject data) {
        JsonObject itemObject = data.getAsJsonObject("item");
        Item item = itemObject == null || !itemObject.has("type")
                ? null
                : Item.getByNameOrId(itemObject.get("type").getAsString().toLowerCase(Locale.ROOT));

        return new ItemStack(item == null ? Item.getItemFromBlock(Blocks.barrier) : item);
    }

    private void fetchPitEventsAsync() {
        if (System.currentTimeMillis() < nextFetchAt || !fetching.compareAndSet(false, true)) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            long delay = FETCH_RETRY_MILLIS;

            try {
                List<PitEvent> events = fetchPitEvents();

                if (events != null) {
                    pitEventsCache = events;
                    delay = FETCH_INTERVAL_MILLIS;
                }
            } finally {
                nextFetchAt = System.currentTimeMillis() + delay;
                fetching.set(false);
            }
        });
    }

    private static List<PitEvent> fetchPitEvents() {
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection) new URL(PIT_EVENTS_URL).openConnection();
            connection.setConnectTimeout(HTTP_TIMEOUT_MILLIS);
            connection.setReadTimeout(HTTP_TIMEOUT_MILLIS);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");

            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }

            try (Reader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                return parsePitEvents(new JsonParser().parse(reader).getAsJsonArray());
            }
        } catch (IOException | RuntimeException exception) {
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static List<PitEvent> parsePitEvents(JsonArray array) {
        List<PitEvent> events = new ArrayList<>();

        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }

            JsonObject object = element.getAsJsonObject();

            if (!object.has("event") || !object.has("timestamp")) {
                continue;
            }

            events.add(new PitEvent(object.get("event").getAsString(), object.get("timestamp").getAsLong()));
        }

        events.sort(Comparator.comparingLong(PitEvent::timestamp));
        return List.copyOf(events);
    }

    private void clearState() {
        gameStartTime = 0L;
        gameStarted = false;
        serverTimers.clear();
    }

    private void startNow() {
        gameStarted = true;
        gameStartTime = System.currentTimeMillis();
    }

    private void hide() {
        setSize(0.0D, 0.0D);
    }

    private void drawEventTimers(HudModule hud) {
        List<TimerRow> rows = liveRows(hud);

        if (rows.isEmpty()) {
            if (!(mc.currentScreen instanceof GuiChat)) {
                hide();
                return;
            }

            rows = previewRows();
        }

        CustomFontRenderer font = font(hud);
        String[] times = new String[rows.size()];
        float maxContentWidth = PANEL_WIDTH - (PADDING + ICON_SIZE + PADDING);

        for (int i = 0; i < times.length; i++) {
            times[i] = formatDuration(rows.get(i).remainingSeconds());
        }

        int hudWidth = PANEL_WIDTH;
        int hudHeight = HEADER_HEIGHT + rows.size() * ROW_HEIGHT + PADDING;

        setSize(hudWidth, hudHeight);

        HudTransform.push(getX(), getY(), HudModule.scale());

        try {
            panelHeader(font, TITLE);
            panelBody();

            int rowY = HEADER_HEIGHT + PADDING;
            int textX = PADDING + ICON_SIZE + PADDING;

            for (int i = 0; i < times.length; i++) {
                TimerRow row = rows.get(i);

                drawItem(row.icon(), PADDING, rowY);
                font.drawStringWithShadow(HudText.fit(font, row.label(), maxContentWidth), textX, rowY,
                        row.passed() ? COLOR_PASSED_LABEL : COLOR_WHITE);
                font.drawStringWithShadow(HudText.fit(font, times[i], maxContentWidth), textX, rowY + TIME_OFFSET,
                        row.passed() ? COLOR_PASSED_TIME : COLOR_TIME);

                rowY += ROW_HEIGHT;
            }

            panelBorder();
        } finally {
            HudTransform.pop();
        }
    }

    private List<TimerRow> liveRows(HudModule hud) {
        if (!GameComponent.isHypixel() && !GameComponent.isRewound()) {
            return List.of();
        }

        GameState game = GameComponent.state();

        if (game == GameState.NONE || !isTimerEnabled(game, hud) || (GameComponent.isRewound() && game != GameState.PIT)) {
            return List.of();
        }

        if (game == GameState.SKYWARS) {
            syncSkywarsStart();
        } else if (game == GameState.PIT) {
            if (GameComponent.isRewound()) {
                return rewoundPitRows(System.currentTimeMillis());
            }

            fetchPitEventsAsync();

            if (!gameStarted) {
                startNow();
            }
        }

        return rowsFor(game);
    }

    private static List<TimerRow> rewoundPitRows(long now) {
        List<TimerRow> rows = new ArrayList<>();
        RewoundPitEvent current = RewoundModApiComponent.INSTANCE.getCurrentPitEvent();

        if (current != null && current.endTime() > now) {
            rows.add(new TimerRow(pitLabel(current), pitIcon(current), (current.endTime() - now) / 1000L, false));
        }

        for (RewoundPitEvent event : RewoundModApiComponent.INSTANCE.getUpcomingPitEvents()) {
            if (event.startTime() <= now) {
                continue;
            }

            if (rows.size() >= MAX_PIT_ROWS) {
                break;
            }

            rows.add(new TimerRow(pitLabel(event), pitIcon(event), (event.startTime() - now) / 1000L, false));
        }

        return rows;
    }

    private static String pitLabel(RewoundPitEvent event) {
        String label = PIT_EVENT_LABELS.get(event.id().toLowerCase(Locale.ROOT));

        return label != null ? label : titleCase(event.name());
    }

    private static ItemStack pitIcon(RewoundPitEvent event) {
        String label = PIT_EVENT_LABELS.get(event.id().toLowerCase(Locale.ROOT));

        if (label != null) {
            ItemStack icon = PIT_ICONS.get(label);

            if (icon != null) {
                return icon;
            }
        }

        ItemStack namedIcon = PIT_ICONS.get(event.name());

        if (namedIcon != null) {
            return namedIcon;
        }

        for (Map.Entry<String, ItemStack> entry : PIT_ICONS.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(event.name())) {
                return entry.getValue();
            }
        }

        return PIT_DEFAULT_ICON;
    }

    private static String titleCase(String value) {
        if (value == null || value.isBlank()) {
            return "Event";
        }

        StringBuilder builder = new StringBuilder(value.length());
        boolean capitalize = true;

        for (char character : value.toCharArray()) {
            if (character == ' ' || character == '-') {
                builder.append(' ');
                capitalize = true;
            } else if (capitalize) {
                builder.append(Character.toUpperCase(character));
                capitalize = false;
            } else {
                builder.append(Character.toLowerCase(character));
            }
        }

        return builder.toString().trim();
    }

    private static List<TimerRow> previewRows() {
        List<TimerRow> rows = new ArrayList<>();

        for (TimerEntry timer : BEDWARS_TIMERS.subList(0, PREVIEW_ROWS)) {
            rows.add(new TimerRow(timer.label(), timer.icon(), timer.atSeconds(), false));
        }

        return rows;
    }

    private List<TimerRow> rowsFor(GameState game) {
        long now = System.currentTimeMillis();

        if (game == GameState.BEDWARS && !serverTimers.isEmpty()) {
            List<TimerRow> rows = new ArrayList<>();

            for (ServerTimer timer : serverTimers.values()) {
                long remaining = timer.remainingSeconds(now);
                rows.add(new TimerRow(timer.label(), timer.icon(), remaining, remaining <= 0L));
            }

            return rows;
        }

        if (game == GameState.PIT) {
            List<TimerRow> rows = pitApiRows(now);

            if (!rows.isEmpty()) {
                return rows;
            }
        }

        if (!gameStarted) {
            return List.of();
        }

        long elapsedSeconds = (now - gameStartTime) / 1000L;
        List<TimerRow> rows = new ArrayList<>();

        for (TimerEntry timer : timersFor(game)) {
            long remaining = remainingSeconds(timer, elapsedSeconds);
            rows.add(new TimerRow(timer.label(), timer.icon(), remaining, !timer.repeating() && remaining <= 0L));
        }

        return rows;
    }

    private List<TimerRow> pitApiRows(long now) {
        List<TimerRow> rows = new ArrayList<>();

        for (PitEvent event : pitEventsCache) {
            if (event.timestamp() <= now) {
                continue;
            }

            if (rows.size() >= MAX_PIT_ROWS) {
                break;
            }

            rows.add(new TimerRow(event.name(), PIT_ICONS.getOrDefault(event.name(), PIT_DEFAULT_ICON),
                    (event.timestamp() - now) / 1000L, false));
        }

        return rows;
    }

    private boolean isTimerEnabled(GameState game, HudModule hud) {
        return switch (game) {
            case BEDWARS -> HudModule.bedwarsTimers.getValue();
            case SKYWARS -> HudModule.skywarsTimers.getValue();
            case PIT -> HudModule.pitTimers.getValue();
            default -> false;
        };
    }

    private List<TimerEntry> timersFor(GameState game) {
        return switch (game) {
            case BEDWARS -> BEDWARS_TIMERS;
            case SKYWARS -> GameComponent.scoreboardTitle().contains("mega") ? SKYWARS_MEGA_TIMERS : SKYWARS_STANDARD_TIMERS;
            case PIT -> PIT_TIMERS;
            default -> List.of();
        };
    }

    private static void drawItem(ItemStack stack, double x, double y) {
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        HudTransform.push(x, y);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();

        float previousAlpha = MinecraftAlphaUtils.set(FadeComponent.multiplier());

        try {
            mc.getRenderItem().renderItemIntoGUI(stack, 0, 0);
        } finally {
            MinecraftAlphaUtils.restore(previousAlpha);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();

            if (depthTest) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }

            GlStateManager.enableTexture2D();
            HudTransform.pop();
        }
    }

    private static CustomFontRenderer font(HudModule hud) {
        return FontUtils.getFont(HudModule.customFont.getValue() ? "focus" : "mc", 18, (float) HudModule.scale());
    }

    private static boolean containsAny(String message, String[] phrases) {
        for (String phrase : phrases) {
            if (message.contains(phrase)) {
                return true;
            }
        }

        return false;
    }

    private void syncSkywarsStart() {
        long now = System.currentTimeMillis();
        long elapsedSeconds = scoreboardElapsedSeconds();

        if (elapsedSeconds >= 0L) {
            long inferredStart = now - elapsedSeconds * 1000L;

            if (!gameStarted || Math.abs(inferredStart - gameStartTime) > SYNC_TOLERANCE_MILLIS) {
                gameStartTime = inferredStart;
            }
        } else if (!gameStarted) {
            gameStartTime = now;
        }

        gameStarted = true;
    }

    private long scoreboardElapsedSeconds() {
        if (mc.theWorld == null) {
            return -1L;
        }

        Scoreboard scoreboard = mc.theWorld.getScoreboard();
        ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(1);

        if (objective == null) {
            return -1L;
        }

        for (Score score : scoreboard.getSortedScores(objective)) {
            String playerName = score.getPlayerName();

            if (playerName == null || playerName.startsWith("#")) {
                continue;
            }

            String line = EnumChatFormatting.getTextWithoutFormattingCodes(
                    ScorePlayerTeam.formatPlayerName(scoreboard.getPlayersTeam(playerName), playerName));
            String lower = line.toLowerCase(Locale.ROOT);

            if (!lower.contains("time") || containsAny(lower, ELAPSED_EXCLUSIONS)) {
                continue;
            }

            Matcher matcher = SCOREBOARD_TIME_PATTERN.matcher(line);

            if (!matcher.find()) {
                continue;
            }

            int seconds = Integer.parseInt(matcher.group(2));

            if (seconds < 60) {
                return Integer.parseInt(matcher.group(1)) * 60L + seconds;
            }
        }

        return -1L;
    }

    private static long remainingSeconds(TimerEntry timer, long elapsedSeconds) {
        if (!timer.repeating()) {
            return Math.max(0L, timer.atSeconds() - elapsedSeconds);
        }

        long remaining = timer.atSeconds() - elapsedSeconds % PIT_CYCLE_SECONDS;
        return remaining < 0L ? remaining + PIT_CYCLE_SECONDS : remaining;
    }

    private static String formatDuration(long totalSeconds) {
        return totalSeconds / 60 + "m " + totalSeconds % 60 + "s";
    }
}