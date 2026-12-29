package unlegit.focus.core.settings;

import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.modules.Module;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public abstract class Setting<T> {

    private static final List<Setting<?>> QUEUED = new ArrayList<>();

    @Getter
    protected final String label;
    protected final Supplier<Boolean> visible;
    @Setter
    @Getter
    private T value;

    protected Setting(String label, T value) {
        this(label, value, () -> true);
    }

    protected Setting(String label, T value, Supplier<Boolean> visible) {
        this.label = label;
        this.value = value;
        this.visible = visible;
        QUEUED.add(this);
    }

    public static Setting<?> byLabel(Module module, String name) {
        return byLabel(module.getSettings(), name);
    }

    private static Setting<?> byLabel(List<Setting<?>> settings, String name) {
        for (Setting<?> setting : settings) {
            if (!(setting instanceof SectionSetting)
                    && name.equalsIgnoreCase(setting.getLabel().replace(" ", ""))) {
                return setting;
            }
        }

        for (Setting<?> setting : settings) {
            if (setting instanceof SectionSetting) {
                Setting<?> found = byLabel(((SectionSetting) setting).getChildren(), name);

                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    public boolean isVisible() {
        return visible.get();
    }

    public abstract void reset();

    protected boolean isEditable() {
        return true;
    }

    public static List<Setting<?>> drainQueued() {
        List<Setting<?>> drained = new ArrayList<>(QUEUED);
        QUEUED.clear();
        return drained;
    }

    public static void unqueue(Setting<?> setting) {
        QUEUED.remove(setting);
    }

}