package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public class SectionSetting extends Setting<Boolean> {

    private final boolean defaultExpanded;
    private final List<Setting<?>> children = new ArrayList<>();

    public SectionSetting(String label) {
        this(label, false, () -> true);
    }

    public SectionSetting(String label, Supplier<Boolean> visible) {
        this(label, true, visible);
    }

    public SectionSetting(String label, boolean expanded, Supplier<Boolean> visible) {
        super(label, expanded, visible);
        this.defaultExpanded = expanded;
    }

    public List<Setting<?>> getChildren() {
        return Collections.unmodifiableList(children);
    }

    private <T extends Setting<?>> T addChild(T setting) {
        children.add(setting);
        return setting;
    }

    public BoolSetting bool(String label, boolean value) {
        return addChild(new BoolSetting(label, value));
    }

    public BoolSetting bool(String label, boolean value, Supplier<Boolean> visible) {
        return addChild(new BoolSetting(label, value, visible));
    }

    public NumberSetting number(String label, double value, double min, double max, double increment) {
        return addChild(new NumberSetting(label, value, min, max, increment));
    }

    public NumberSetting number(String label, double value, double min, double max, double increment,
                                Representation representation) {
        return addChild(new NumberSetting(label, value, min, max, increment, representation));
    }

    public NumberSetting number(String label, double value, double min, double max, double increment,
                                Supplier<Boolean> visible) {
        return addChild(new NumberSetting(label, value, min, max, increment, visible));
    }

    public NumberSetting number(String label, double value, double min, double max, double increment,
                                Supplier<Boolean> visible, Representation representation) {
        return addChild(new NumberSetting(label, value, min, max, increment, visible, representation));
    }

    public ColorSetting color(String label, int value) {
        return addChild(new ColorSetting(label, value));
    }

    public ColorSetting color(String label, int value, Supplier<Boolean> visible) {
        return addChild(new ColorSetting(label, value, visible));
    }

    public BindSetting bind(String label, int value) {
        return addChild(new BindSetting(label, value));
    }

    public BindSetting bind(String label, int value, Supplier<Boolean> visible) {
        return addChild(new BindSetting(label, value, visible));
    }

    public <T extends Enum<T>> ModeSetting<T> mode(String label, T value) {
        return addChild(new ModeSetting<>(label, value));
    }

    public <T extends Enum<T>> ModeSetting<T> mode(String label, T value, Supplier<Boolean> visible) {
        return addChild(new ModeSetting<>(label, value, visible));
    }

    public ModeSetting<String> mode(String label, String value, String... modes) {
        return addChild(ModeSetting.text(label, value, modes));
    }

    public ModeSetting<String> mode(String label, Supplier<Boolean> visible, String value, String... modes) {
        return addChild(ModeSetting.text(label, visible, value, modes));
    }

    @SafeVarargs
    public final <T extends Enum<T>> MultiModeSetting<T> multimode(String label, T... values) {
        return addChild(new MultiModeSetting<>(label, values));
    }

    public StringSetting string(String label, String value) {
        return addChild(new StringSetting(label, value));
    }

    public StringSetting string(String label, String value, Supplier<Boolean> visible) {
        return addChild(new StringSetting(label, value, visible));
    }

    @Override
    public void reset() {
        setValue(defaultExpanded);

        for (Setting<?> child : children) {
            child.reset();
        }
    }
}
