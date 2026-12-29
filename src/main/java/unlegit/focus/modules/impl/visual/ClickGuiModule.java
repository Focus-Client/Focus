package unlegit.focus.modules.impl.visual;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiScreen;
import unlegit.focus.Focus;
import unlegit.focus.core.gui.click.dropdown.DropdownClickGui;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

import java.util.HashMap;
import java.util.Map;

public class ClickGuiModule extends Module {

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.DROPDOWN);
    public static final BoolSetting keepExpanded = bool("Keep Expanded", true);
    public static final BoolSetting outline = bool("Outline", false);

    private double guiOffsetX;
    private double guiOffsetY;

    private final Map<String, double[]> panelOffsets = new HashMap<>();

    private DropdownClickGui dropdownScreen;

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

    public static BoolSetting outline() {
        return instance().outline;
    }

    public GuiScreen screen() {
        return dropdownScreen();
    }

    public DropdownClickGui dropdownScreen() {
        if (dropdownScreen == null) {
            dropdownScreen = new DropdownClickGui();
        }

        return dropdownScreen;
    }

    @Override
    public void onEnable() {
        mc.displayGuiScreen(screen());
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
}