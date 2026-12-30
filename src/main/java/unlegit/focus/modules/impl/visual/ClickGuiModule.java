package unlegit.focus.modules.impl.visual;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.gui.click.dropdown.DropdownClickGui;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.KeyUtils;

import java.util.HashMap;
import java.util.Map;

public class ClickGuiModule extends Module {

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.DROPDOWN);
    public static final ModeSetting<AnimeGirl> animeGirl = mode("Anime Girl", AnimeGirl.NONE);
    public static final BoolSetting keepExpanded = bool("Keep Expanded", true);
    public static final BoolSetting outline = bool("Outline", false);
    public static final NumberSetting guiScale = number("GUI Scale", 1.0D, 0.5D, 1.5D, 0.05D);

    private double guiOffsetX;
    private double guiOffsetY;

    private final Map<String, double[]> panelOffsets = new HashMap<>();

    private boolean pendingOpen;
    private GuiScreen previousScreen;

    public ClickGuiModule() {
        super("Click GUI", "Opens the Focus Click GUI", ModuleCategory.VISUAL);
        this.setKey(Keyboard.KEY_RSHIFT);
    }

    public static ClickGuiModule instance() {
        return Focus.INSTANCE.getModuleManager().getModule(ClickGuiModule.class);
    }

    public static ModeSetting<Mode> mode() {
        return instance().mode;
    }

    public static BoolSetting keepExpanded() {
        return instance().keepExpanded;
    }

    public static double guiScale() {
        return guiScale.getValue();
    }

    public static BoolSetting outline() {
        return instance().outline;
    }

    public GuiScreen screen() {
        return dropdownScreen();
    }

    public DropdownClickGui dropdownScreen() {
        return new DropdownClickGui();
    }

    @Override
    public void toggle() {
        if (isEnabled() && !isClickGuiScreen(mc.currentScreen)) {
            pendingOpen = true;
            openPending();
            return;
        }

        super.toggle();
    }

    @Override
    public void onEnable() {
        pendingOpen = true;
        openPending();
    }

    @Override
    public void onDisable() {
        pendingOpen = false;
        GuiScreen screen = mc.currentScreen;

        if (screen instanceof DropdownClickGui) {
            ((DropdownClickGui) screen).beginClose();
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        openPending();
    }

    private void openPending() {
        if (!pendingOpen) {
            return;
        }

        if (isClickGuiScreen(mc.currentScreen)) {
            pendingOpen = false;
            return;
        }

        pendingOpen = false;
        GuiScreen screen = screen();

        if (mc.currentScreen == null) {
            previousScreen = null;
            mc.displayGuiScreen(screen);
            return;
        }

        previousScreen = mc.currentScreen;
        mc.setIngameNotInFocus();
        ScaledResolution resolution = new ScaledResolution(mc);
        mc.currentScreen = screen;
        screen.setWorldAndResolution(mc, resolution.getScaledWidth(), resolution.getScaledHeight());
        mc.skipRenderWorld = false;
    }

    public static boolean handleScreenKey(int key) {
        ClickGuiModule module = instance();

        if (module == null || key == Keyboard.KEY_NONE || !KeyUtils.sameKey(module.getKey(), key)) {
            return false;
        }

        GuiScreen current = mc.currentScreen;

        if (!(current instanceof GuiContainer) && !(current instanceof GuiIngameMenu)) {
            return false;
        }

        module.toggle();
        return true;
    }

    public void drawPreviousScreen(int mouseX, int mouseY, float partialTicks) {
        if (previousScreen == null || mc.currentScreen == previousScreen) {
            return;
        }

        previousScreen.drawScreen(mouseX, mouseY, partialTicks);

        if (mc.entityRenderer != null) {
            mc.entityRenderer.setupOverlayRendering();
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public void resizePreviousScreen(int width, int height) {
        if (previousScreen != null) {
            previousScreen.onResize(mc, width, height);
        }
    }

    public void finishClose(GuiScreen screen) {
        GuiScreen target = previousScreen;
        previousScreen = null;

        if (mc.currentScreen != screen) {
            return;
        }

        if (target == null) {
            mc.displayGuiScreen(null);
            return;
        }

        screen.onGuiClosed();
        mc.currentScreen = target;
    }

    public GuiScreen getPreviousScreen() {
        return previousScreen;
    }

    public void clearPreviousScreen() {
        previousScreen = null;
    }

    public boolean backgroundPausesGame() {
        return previousScreen != null && previousScreen.doesGuiPauseGame();
    }

    private boolean isClickGuiScreen(GuiScreen screen) {
        return screen instanceof DropdownClickGui;
    }

    public double getGuiOffsetX() {
        return guiOffsetX;
    }

    public double getGuiOffsetY() {
        return guiOffsetY;
    }

    public void setGuiOffset(double x, double y) {
        this.guiOffsetX = x;
        this.guiOffsetY = y;
    }

    public double[] getPanelOffset(String key) {
        return panelOffsets.get(key);
    }

    public void setPanelOffset(String key, double x, double y) {
        panelOffsets.put(key, new double[]{x, y});
    }

    @Override
    public JsonObject save() {
        JsonObject object = super.save();
        JsonObject position = new JsonObject();

        position.addProperty("x", guiOffsetX);
        position.addProperty("y", guiOffsetY);

        JsonObject panels = new JsonObject();

        for (Map.Entry<String, double[]> entry : panelOffsets.entrySet()) {
            JsonObject panel = new JsonObject();

            panel.addProperty("x", entry.getValue()[0]);
            panel.addProperty("y", entry.getValue()[1]);
            panels.add(entry.getKey(), panel);
        }

        position.add("Panels", panels);

        object.add("ClickGuiPosition", position);
        return object;
    }

    @Override
    public void load(JsonObject object) {
        super.load(object);

        if (!object.has("ClickGuiPosition") || !object.get("ClickGuiPosition").isJsonObject()) {
            return;
        }

        JsonObject position = object.getAsJsonObject("ClickGuiPosition");

        if (position.has("x")) {
            guiOffsetX = position.get("x").getAsDouble();
        }

        if (position.has("y")) {
            guiOffsetY = position.get("y").getAsDouble();
        }

        panelOffsets.clear();

        if (position.has("Panels") && position.get("Panels").isJsonObject()) {
            JsonObject panels = position.getAsJsonObject("Panels");

            for (String key : panels.keySet()) {
                if (!panels.get(key).isJsonObject()) {
                    continue;
                }

                JsonObject panel = panels.getAsJsonObject(key);
                double x = panel.has("x") ? panel.get("x").getAsDouble() : 0.0D;
                double y = panel.has("y") ? panel.get("y").getAsDouble() : 2.0D;

                panelOffsets.put(key, new double[]{x, y});
            }
        }
    }

    public enum Mode {
        DROPDOWN("Dropdown");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum AnimeGirl {
        NONE("None"),
        AME_CHAN("Ame-chan"),
        KONATA("Konata"),
        AKAME("Akame"),
        ESDEATH("Esdeath"),
        YURI("Yuri"),
        MIYABI("Miyabi"),
        ASUNA("Asuna"),
        YUKINO("Yukino");

        public final String name;

        AnimeGirl(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
