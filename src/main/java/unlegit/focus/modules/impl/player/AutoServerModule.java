package unlegit.focus.modules.impl.player;

import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.event.ClickEvent;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StringUtils;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.MultiModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.StringSetting;
import unlegit.focus.components.impl.GameComponent;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.TimerUtils;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutoServerModule extends Module {

    public AutoServerModule() {
        super("Auto Server", "Answers server chat: registers, queues games, accepts policies, reports and blames", ModuleCategory.PLAYER);
    }

    private static final String[] REGISTER_KEYWORDS = {
            "/register",
            "/reg",
            "/registrar",
            "/зарег",
            "/rejestracja",
            "/cadastrar",
            "/kayit",
            "/enregistrer"
    };

    private static final String[] EXCUSES = {
            "%s is hacking, reported",
            "%s is definitely cheating",
            "reported %s for hacks, no way that was legit",
            "%s is using a hacked client",
            "%s you're cheating, reported",
            "how is %s not banned yet"
    };

    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final long SEND_GAP_MS = 400L;
    private static final long REGISTER_GAP_MS = 3_000L;
    private static final int MAX_REGISTER_ATTEMPTS = 3;
    private static final long LIMBO_GAP_MS = 3_000L;
    private static final long PLAY_GAP_MS = 1_000L;
    private static final long POLICY_GAP_MS = 1_000L;

    public enum Mode {
        REGISTER("Register"),
        AUTO_PLAY("Auto Play"),
        POLICIES("Policies"),
        AUTO_REPORT("Auto Report"),
        AUTO_EXCUSE("Auto Excuse");

        private final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final MultiModeSetting<Mode> modes = multimode("Modes", Mode.REGISTER, Mode.AUTO_PLAY);
    public static final StringSetting password = string("Password", "focus123", () -> modes.isSelected(Mode.REGISTER));
    public static final BoolSetting doublePassword = bool("Double Password", true, () -> modes.isSelected(Mode.REGISTER));
    public static final BoolSetting onlyInGame = bool("Only In Game", true, () -> modes.isSelected(Mode.AUTO_REPORT));
    public static final NumberSetting reportDelay = number("Report Delay", 1_500, 500, 10_000, 100, () -> modes.isSelected(Mode.AUTO_REPORT));

    private final TimerUtils sendTimer = new TimerUtils();
    private final TimerUtils registerTimer = new TimerUtils();
    private final TimerUtils limboTimer = new TimerUtils();
    private final TimerUtils playTimer = new TimerUtils();
    private final List<String> reportQueue = new ArrayList<>();
    private final Set<String> reported = new HashSet<>();
    private final Set<String> blamed = new HashSet<>();

    private int registerAttempts;
    private int reportTicks;
    private boolean acceptedPolicies;
    private boolean gameActive;
    private String patternOwner;
    private Pattern deathPattern;

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (!(event.getPacket() instanceof S02PacketChat chat) || chat.getChatComponent() == null) {
            return;
        }

        if (mc.thePlayer == null) {
            return;
        }

        String raw = StringUtils.stripControlCodes(chat.getChatComponent().getUnformattedText());

        if (modes.isSelected(Mode.REGISTER)) {
            handleRegister(raw);
        }

        if (modes.isSelected(Mode.AUTO_PLAY)) {
            handleAutoPlay(chat, raw);
        }

        if (modes.isSelected(Mode.AUTO_EXCUSE)) {
            handleAutoExcuse(raw);
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (getSuffix() != suffix()) {
            setSuffix(suffix());
        }

        if (modes.isSelected(Mode.POLICIES)) {
            handlePolicies();
        }

        if (modes.isSelected(Mode.AUTO_REPORT)) {
            handleReporting();
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    @Override
    public void onEnable() {
        reset();
        if (getSuffix() != "Idle")
            setSuffix("Idle");

        if (!onlyInGame.getValue()) {
            queueReports();
        }
    }

    @Override
    public void onDisable() {
        reset();
    }

    private void handleRegister(String message) {
        if (registerAttempts >= MAX_REGISTER_ATTEMPTS || !registerTimer.hasTimeElapsed(REGISTER_GAP_MS)) {
            return;
        }

        String value = password.getValue() == null ? "" : password.getValue().trim();

        if (value.isEmpty()) {
            return;
        }

        String command = findRegisterCommand(message);

        if (command == null) {
            return;
        }

        registerTimer.reset();
        registerAttempts++;

        if (!sendChat(command + " " + (doublePassword.getValue() ? value + " " + value : value))) {
            return;
        }

        NotificationComponent.pop(getLabel(), "Registered with " + command);
    }

    private String findRegisterCommand(String message) {
        for (String token : message.toLowerCase(Locale.ROOT).split("\\s+")) {
            String command = commandFrom(token);

            if (command.isEmpty()) {
                continue;
            }

            for (String keyword : REGISTER_KEYWORDS) {
                if (command.equals(keyword)) {
                    return command;
                }
            }
        }

        return null;
    }

    private String commandFrom(String token) {
        int start = token.indexOf('/');

        if (start < 0) {
            return "";
        }

        int end = start + 1;

        while (end < token.length() && Character.isLetterOrDigit(token.charAt(end))) {
            end++;
        }

        return token.substring(start, end);
    }

    private void handlePolicies() {
        if (!GameComponent.isHypixel() || acceptedPolicies || !(mc.currentScreen instanceof GuiScreenBook)) {
            return;
        }

        if (!sendTimer.hasTimeElapsed(POLICY_GAP_MS)) {
            return;
        }

        acceptedPolicies = true;

        if (sendChat("/policies accept")) {
            NotificationComponent.pop(getLabel(), "Policies accepted");
        }
    }

    private void handleAutoPlay(S02PacketChat chat, String raw) {
        if (chat.isChat()) {
            return;
        }

        String lower = raw.toLowerCase(Locale.ROOT);

        if (lower.contains("spawned in limbo") && limboTimer.hasTimeElapsed(LIMBO_GAP_MS)) {
            limboTimer.reset();

            if (sendChat("/lobby")) {
                NotificationComponent.pop(getLabel(), "Sent to limbo, back to lobby");
            }

            return;
        }

        if (lower.contains("play again") && playTimer.hasTimeElapsed(PLAY_GAP_MS)) {
            String command = findPlayCommand(chat.getChatComponent());

            if (command == null) {
                return;
            }

            playTimer.reset();

            if (sendChat(command)) {
                NotificationComponent.pop(getLabel(), "Queued a new game");
            }
        }
    }

    private String findPlayCommand(IChatComponent component) {
        if (component == null) {
            return null;
        }

        String own = component.getUnformattedTextForChat();

        if (own != null && !own.isEmpty()) {
            for (String token : own.split("\\s+")) {
                if (isPlayCommand(token)) {
                    return token.trim();
                }
            }
        }

        ChatStyle style = component.getChatStyle();

        if (style != null) {
            ClickEvent click = style.getChatClickEvent();

            if (click != null && click.getValue() != null && isPlayCommand(click.getValue())) {
                return click.getValue().trim();
            }
        }

        for (IChatComponent sibling : component.getSiblings()) {
            String found = findPlayCommand(sibling);

            if (found != null) {
                return found;
            }
        }

        return null;
    }

    private boolean isPlayCommand(String value) {
        String text = value.trim();
        return text.startsWith("/play") && !text.contains(".") && text.length() > 5;
    }

    private void handleReporting() {
        GameComponent.GameState state = GameComponent.state();
        boolean inGame = state != GameComponent.GameState.NONE;

        if (inGame && !gameActive) {
            queueReports();
        }

        gameActive = inGame;

        if (reportQueue.isEmpty()) {
            return;
        }

        if (onlyInGame.getValue() && !inGame) {
            return;
        }

        if (reportTicks > 0) {
            reportTicks--;
            return;
        }

        String target = reportQueue.remove(0);
        reported.add(target);
        reportTicks = Math.max(4, (int) Math.round(reportDelay.getValue() / 50.0));

        sendChat("/report " + target + " cheating");
    }

    private void queueReports() {
        if (mc.thePlayer == null || mc.getNetHandler() == null) {
            return;
        }

        String self = mc.thePlayer.getName();

        for (NetworkPlayerInfo info : new ArrayList<>(mc.getNetHandler().getPlayerInfoMap())) {
            String name = info.getGameProfile() == null ? null : info.getGameProfile().getName();

            if (name == null || name.equalsIgnoreCase(self) || reported.contains(name) || reportQueue.contains(name)) {
                continue;
            }

            if (PLAYER_NAME.matcher(name).matches()) {
                reportQueue.add(name);
            }
        }

        if (!reportQueue.isEmpty()) {
            NotificationComponent.pop(getLabel(), "Reporting " + reportQueue.size() + " players");
        }
    }

    private void handleAutoExcuse(String raw) {
        if (mc.thePlayer == null) {
            return;
        }

        String message = raw.trim();
        String self = mc.thePlayer.getName();

        if (message.length() <= self.length() || !message.regionMatches(true, 0, self, 0, self.length())) {
            return;
        }

        Matcher matcher = deathMatcher(self).matcher(message);

        if (!matcher.find()) {
            return;
        }

        String killer = matcher.group(1);

        if (killer.equalsIgnoreCase(self) || blamed.contains(killer.toLowerCase(Locale.ROOT))) {
            return;
        }

        String excuse = String.format(EXCUSES[ThreadLocalRandom.current().nextInt(EXCUSES.length)], killer);

        if (!sendChat(excuse)) {
            return;
        }

        blamed.add(killer.toLowerCase(Locale.ROOT));
    }

    private Pattern deathMatcher(String self) {
        if (patternOwner != null && patternOwner.equals(self)) {
            return deathPattern;
        }

        patternOwner = self;
        deathPattern = Pattern.compile("^" + Pattern.quote(self) + " (?:was|got|has been) .*?\\b(?:by|from) ([A-Za-z0-9_]{1,16})\\b", Pattern.CASE_INSENSITIVE);

        return deathPattern;
    }

    private boolean sendChat(String message) {
        if (mc.thePlayer == null || message == null || message.isEmpty()) {
            return false;
        }

        if (!sendTimer.hasTimeElapsed(SEND_GAP_MS)) {
            return false;
        }

        sendTimer.reset();
        mc.thePlayer.sendChatMessage(message);

        return true;
    }

    private String suffix() {
        List<Mode> active = new ArrayList<>();

        for (Mode mode : Mode.values()) {
            if (modes.isSelected(mode)) {
                active.add(mode);
            }
        }

        if (active.isEmpty()) {
            return "None";
        }

        if (active.size() == 1) {
            return active.get(0).toString();
        }

        return active.size() + " modes";
    }

    private void reset() {
        reportQueue.clear();
        reported.clear();
        blamed.clear();
        registerAttempts = 0;
        reportTicks = 0;
        acceptedPolicies = false;
        gameActive = false;
        patternOwner = null;
        deathPattern = null;
    }
}
