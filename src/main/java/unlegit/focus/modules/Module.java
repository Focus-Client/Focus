package unlegit.focus.modules;

import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.Focus;
import unlegit.focus.core.config.ConfigValues;
import unlegit.focus.core.config.Saveable;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.core.settings.impl.*;
import unlegit.focus.utilities.intefaces.IMinecraft;

import java.util.*;
import java.util.function.Supplier;

@Getter
public abstract class Module implements IMinecraft, Saveable {

    private final String label;
    private final String description;
    private final ModuleCategory category;

    @Setter
    private int key;
    private boolean enabled;
    @Setter
    private boolean hidden;
    @Setter
    private boolean cancelled;

    @Getter
    @Setter
    private String suffix;

    private final List<Setting<?>> settings = new ArrayList<>();

    protected Module(String label, String description, ModuleCategory category) {
        this.label = label;
        this.description = description;
        this.category = category;
        this.key = Keyboard.KEY_NONE;
        registerQueued();
    }

    private void registerQueued() {
        List<Setting<?>> queued = Setting.drainQueued();
        Set<Setting<?>> nested = new HashSet<>();

        for (Setting<?> setting : queued) {
            collectNested(setting, nested);
        }

        for (Setting<?> setting : queued) {
            if (!nested.contains(setting)) {
                settings.add(setting);
            }
        }
    }

    private static void collectNested(Setting<?> setting, Set<Setting<?>> out) {
        if (!(setting instanceof SectionSetting)) {
            return;
        }

        for (Setting<?> child : ((SectionSetting) setting).getChildren()) {
            out.add(child);
            collectNested(child, out);
        }
    }

    protected <T extends Setting<?>> T addSetting(T setting) {
        Setting.unqueue(setting);
        settings.add(setting);
        return setting;
    }

    public static BoolSetting bool(String label, boolean value) {
        return new BoolSetting(label, value);
    }

    public static BoolSetting bool(String label, boolean value, Supplier<Boolean> visible) {
        return new BoolSetting(label, value, visible);
    }

    public static NumberSetting number(String label, double value, double min, double max, double increment) {
        return new NumberSetting(label, value, min, max, increment);
    }

    public static NumberSetting number(String label, double value, double min, double max, double increment, Representation representation) {
        return new NumberSetting(label, value, min, max, increment, representation);
    }

    public static NumberSetting number(String label, double value, double min, double max, double increment, Supplier<Boolean> visible) {
        return new NumberSetting(label, value, min, max, increment, visible);
    }

    public static NumberSetting number(String label, double value, double min, double max, double increment, Supplier<Boolean> visible, Representation representation) {
        return new NumberSetting(label, value, min, max, increment, visible, representation);
    }

    public static ColorSetting color(String label, int value) {
        return new ColorSetting(label, value);
    }

    public static ColorSetting color(String label, int value, Supplier<Boolean> visible) {
        return new ColorSetting(label, value, visible);
    }

    public static BindSetting bind(String label, int value) {
        return new BindSetting(label, value);
    }

    public static BindSetting bind(String label, int value, Supplier<Boolean> visible) {
        return new BindSetting(label, value, visible);
    }

    public static <T extends Enum<T>> ModeSetting<T> mode(String label, T value) {
        return new ModeSetting<>(label, value);
    }

    public static <T extends Enum<T>> ModeSetting<T> mode(String label, T value, Supplier<Boolean> visible) {
        return new ModeSetting<>(label, value, visible);
    }

    public static ModeSetting<String> mode(String label, String value, String... modes) {
        return ModeSetting.text(label, value, modes);
    }

    public static ModeSetting<String> mode(String label, Supplier<Boolean> visible, String value, String... modes) {
        return ModeSetting.text(label, visible, value, modes);
    }

    @SafeVarargs
    public static final <T extends Enum<T>> MultiModeSetting<T> multimode(String label, T... values) {
        return new MultiModeSetting<>(label, values);
    }

    public static StringSetting string(String label, String value) {
        return new StringSetting(label, value);
    }

    public static StringSetting string(String label, String value, Supplier<Boolean> visible) {
        return new StringSetting(label, value, visible);
    }

    public static SectionSetting section(String label) {
        return new SectionSetting(label);
    }

    public static SectionSetting section(String label, Supplier<Boolean> visible) {
        return new SectionSetting(label, visible);
    }

    public static Setting<?> setting(Module module, String name) {
        return Setting.byLabel(module, name);
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) {
            return;
        }

        this.enabled = enabled;

        if (enabled) {
            Focus.INSTANCE.getEventBus().subscribe(this);
            onEnable();
        } else {
            cancelled = false;
            Focus.INSTANCE.getEventBus().unsubscribe(this);
            onDisable();
        }
    }

    public boolean isVisible() {
        return enabled && !hidden;
    }

    public void resetSettings() {
        for (Setting<?> setting : settings) {
            setting.reset();
        }
    }

    public void onEnable() {
    }

    public void onDisable() {
    }

    public JsonObject save() {
        JsonObject object = new JsonObject();
        object.addProperty("toggled", enabled);
        object.addProperty("hidden", hidden);

        if (suffix != null) {
            object.addProperty("suffix", suffix);
        }

        JsonObject settingsObject = new JsonObject();
        writeSettings(settings, settingsObject);

        object.add("Settings", settingsObject);
        return object;
    }

    private void writeSettings(List<Setting<?>> source, JsonObject out) {
        for (Setting<?> setting : source) {
            if (setting instanceof SectionSetting) {
                writeSettings(((SectionSetting) setting).getChildren(), out);
            } else {
                out.add(setting.getLabel(), ConfigValues.write(setting));
            }
        }
    }

    public void load(JsonObject object) {
        if (object.has("toggled")) {
            setEnabled(object.get("toggled").getAsBoolean());
        }

        if (object.has("hidden")) {
            hidden = object.get("hidden").getAsBoolean();
        }

        if (object.has("suffix")) {
            suffix = object.get("suffix").getAsString();
        }

        if (!object.has("Settings")) {
            return;
        }

        JsonObject settingsObject = object.getAsJsonObject("Settings");
        readSettings(settings, settingsObject);
    }

    private void readSettings(List<Setting<?>> source, JsonObject settingsObject) {
        for (Setting<?> setting : source) {
            if (setting instanceof SectionSetting) {
                readSettings(((SectionSetting) setting).getChildren(), settingsObject);
            } else if (settingsObject.has(setting.getLabel())) {
                ConfigValues.read(setting, settingsObject.get(setting.getLabel()));
            }
        }
    }

    public List<Setting<?>> getVisibleSettings() {
        List<Setting<?>> visible = new ArrayList<>();
        collectVisible(settings, visible);

        return Collections.unmodifiableList(visible);
    }

    private static void collectVisible(List<Setting<?>> source, List<Setting<?>> out) {
        for (Setting<?> setting : source) {
            if (!setting.isVisible()) {
                continue;
            }

            if (setting instanceof SectionSetting) {
                collectVisible(((SectionSetting) setting).getChildren(), out);
            } else {
                out.add(setting);
            }
        }
    }
}