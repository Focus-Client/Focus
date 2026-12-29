package unlegit.focus.modules.impl.visual;

import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.events.impl.client.MouseScrollEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.LeftClickEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.core.settings.impl.*;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.visual.hud.HudElementManager;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.geom.Rectangle2D;
import java.util.List;

// what a mess, people like HUD stuff in one module, so they get it.
// I personally think it should be split into multiple modules, but whatever.
public class HudModule extends Module {

    private final HudElementManager elements = new HudElementManager();

    public static final SectionSetting generalSection = section("General");
    public static final ModeSetting<Theme> theme = generalSection.mode("Theme", Theme.FOCUS);
    public static final ColorSetting customColor = generalSection.color("Custom Color", ColorUtils.getMainColor().getRGB(),
            () -> theme.getValue() == Theme.CUSTOM);
    public static final ModeSetting<ColorMode> colorMode = generalSection.mode("Color Mode", ColorMode.DARKEN);
    public static final BoolSetting customFont = generalSection.bool("Custom Font", true);
    public static final BoolSetting tabGui = generalSection.bool("Tab GUI", false);
    public static final BoolSetting borders = generalSection.bool("Borders", false);
    public static final NumberSetting guiScale = generalSection.number("GUI Scale", 1.0D, 0.5D, 1.5D, 0.05D);

    public static final SectionSetting watermarkSection = section("Watermark");
    public static final ModeSetting<WatermarkMode> watermarkMode = watermarkSection.mode("Watermark Mode", WatermarkMode.FOCUS);
    public static final StringSetting watermark = watermarkSection.string("Watermark", Focus.NAME, () -> watermarkMode.getValue() != WatermarkMode.LOGO);
    public static final BoolSetting watermarkGradient = watermarkSection.bool("Gradient", true, () -> watermarkMode.getValue() == WatermarkMode.LOGO);

    public static final SectionSetting arrayListSection = section("Array List");
    public static final BoolSetting arrayList = arrayListSection.bool("Array List", true);
    public static final MultiModeSetting<ArrayListOptions> arrayListOptions = arrayListSection.multimode("Array List Options",
            ArrayListOptions.BACKGROUND, ArrayListOptions.Outline, ArrayListOptions.SIDE_LINE);
    public static final NumberSetting backgroundAlpha = arrayListSection.number("Background Alpha", 0.7F, 0.1F, 1.0F, 0.1F,
            () -> arrayListOptions.isSelected(ArrayListOptions.BACKGROUND) && arrayList.getValue());
    public static final ModeSetting<ArrayListColorMode> arrayListColorMode = arrayListSection.mode("Array List Color Mode", ArrayListColorMode.FADE);
    public static final NumberSetting colorSpeed = arrayListSection.number("Color Speed", 1.0D, 0.1D, 5.0D, 0.1D,
            () -> arrayListColorMode.getValue() == ArrayListColorMode.FADE && arrayList.getValue());
    public static final NumberSetting colorSpread = arrayListSection.number("Color Spread", 0.035D, 0.0D, 0.3D, 0.005D,
            () -> arrayListColorMode.getValue() == ArrayListColorMode.FADE && arrayList.getValue());

    public static final SectionSetting infoSection = section("Info Text");
    public static final BoolSetting infoText = infoSection.bool("Info Text", true);
    public static final BoolSetting potionHud = infoSection.bool("Potion HUD", true);
    public static final ModeSetting<InfoTextMode> infoTextMode = infoSection.mode("Info Text Mode", InfoTextMode.NEW, () -> infoText.getValue());

    public static final SectionSetting targetHudSection = section("Target HUD");
    public static final BoolSetting targetHud = targetHudSection.bool("Target HUD", true);
    public static final ModeSetting<TargetHudMode> targetHudMode = targetHudSection.mode("Target HUD Mode", TargetHudMode.FOCUS, () -> targetHud.getValue());
    public static final BoolSetting targetHudGrid = targetHudSection.bool("Target Grid", true, () -> targetHud.getValue());
    public static final BoolSetting targetHudHeader = targetHudSection.bool("Header", true, () -> targetHud.getValue());

    public static final SectionSetting eventTimersSection = section("Event Timers");
    public static final BoolSetting eventTimers = eventTimersSection.bool("Event Timers", true);
    public static final BoolSetting skywarsTimers = eventTimersSection.bool("Skywars", true, () -> eventTimers.getValue());
    public static final BoolSetting bedwarsTimers = eventTimersSection.bool("Bedwars", true, () -> eventTimers.getValue());
    public static final BoolSetting pitTimers = eventTimersSection.bool("Pit", true, () -> eventTimers.getValue());

    public static final SectionSetting mediaInfoSection = section("Media Info");
    public static final BoolSetting mediaInfo = mediaInfoSection.bool("Media Info", true);
    public static final ModeSetting<LyricsMode> mediaLyrics = mediaInfoSection.mode("Lyrics", LyricsMode.SEPARATE);

    public static final SectionSetting playerInfoSection = section("Player Info");
    public static final BoolSetting playerInfo = playerInfoSection.bool("Player Info", false);
    public static final BoolSetting playerInfoHypixel = playerInfoSection.bool("Hypixel Stats", true, () -> playerInfo.getValue());

    public static final SectionSetting sessionInfoSection = section("Session Info");
    public static final BoolSetting sessionInfo = sessionInfoSection.bool("Session Info", true);
    public static final BoolSetting kills = sessionInfoSection.bool("Kills", true, () -> sessionInfo.getValue());
    public static final BoolSetting currentServer = sessionInfoSection.bool("Current Server", true, () -> sessionInfo.getValue());

    public static final SectionSetting scoreboardSection = section("Scoreboard");
    public static final BoolSetting removeScoreboard = scoreboardSection.bool("Remove Scoreboard", false);
    public static final BoolSetting removeScoreboardNumbers = scoreboardSection.bool("Remove Scoreboard Numbers", true, () -> !removeScoreboard.getValue());
    public static final NumberSetting yOffset = scoreboardSection.number("Y Offset", 20, -150, 150, 1, () -> !removeScoreboard.getValue());

    public static final SectionSetting hotbarSection = section("Hotbar");
    public static final BoolSetting interpolateHotbar = hotbarSection.bool("Animate Hotbar", false);

    public HudModule() {
        super("HUD", "Draws the client HUD on screen", ModuleCategory.VISUAL);
    }

    public enum Theme {
        FOCUS("Focus"),
        CUSTOM("Custom"),
        RAINBOW("Rainbow"),
        ASTOLFO("Astolfo"),
        RED("Red"),
        ICE_BLUE("Ice Blue"),
        MONOCHROME("Monochrome"),
        VIOLET("Violet"),
        SAKURA("Sakura"),
        MAGENTA("Magenta"),
        EMERALD("Emerald"),
        AMBER("Amber"),
        AQUA("Aqua"),
        SUNSET("Sunset");

        public final String name;

        Theme(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum WatermarkMode {
        FOCUS("Focus"),
        SIMPLE("Simple"),
        LOGO("Logo");

        public final String name;

        WatermarkMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum InfoTextMode {
        NEW("New"), OLD("Old");

        public final String name;

        InfoTextMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum TargetHudMode {
        FOCUS("Focus"),
        MINECRAFT("Minecraft");

        public final String name;

        TargetHudMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum LyricsMode {
        OFF("Off"),
        INSIDE("Inside"),
        SEPARATE("Separate");

        public final String name;

        LyricsMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum ArrayListOptions {
        BACKGROUND("Background"), Outline("Outline"), SIDE_LINE("Side Line"), ONLY_IMPORTANT("Only Important");

        public final String name;

        ArrayListOptions(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum ColorMode {
        DARKEN("Darken"), LIGHTEN("Lighten");

        public final String name;

        ColorMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum ArrayListColorMode {
        STATIC("Static"), FADE("Fade"), MTF("MTF");

        public final String name;

        ArrayListColorMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static HudModule instance() {
        return Focus.INSTANCE.getModuleManager().getModule(HudModule.class);
    }

    public HudElementManager getElements() {
        return elements;
    }

    public List<Rectangle2D> notificationAreas() {
        return elements.notificationAreas();
    }

    public static StringSetting name() {
        return instance().watermark;
    }

    public static ModeSetting<Theme> theme() {
        return instance().theme;
    }

    public static double scale() {
        return guiScale.getValue();
    }

    public static ColorSetting customColor() {
        return instance().customColor;
    }

    @Override
    public void onEnable() {
        elements.reset();
    }

    @Override
    public void onDisable() {
    }

    @EventLink
    public void onKeyPress(KeyPressEvent event) {
        elements.handleKeyPress(event);
    }

    @EventLink
    public void onMouseScroll(MouseScrollEvent event) {
        if (!(mc.currentScreen instanceof GuiChat)) {
            return;
        }

        ScaledResolution resolution = new ScaledResolution(mc);
        int mouseX = Mouse.getX() * resolution.getScaledWidth() / mc.displayWidth;
        int mouseY = resolution.getScaledHeight() - Mouse.getY() * resolution.getScaledHeight() / mc.displayHeight - 1;

        elements.handleScroll(mouseX, mouseY, event.getWheel());
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        elements.handleWorldJoin(event);
    }

    @EventLink
    public void onPlayerKill(PlayerKillEvent event) {
        elements.handlePlayerKill(event);
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        elements.handleServerPacket(event);
    }

    @EventLink
    public void onRightClick(RightClickEvent event) {
        elements.handleRightClick(event);
    }

    @EventLink
    public void onLeftClick(LeftClickEvent event) {
        elements.handleLeftClick(event);
    }
}