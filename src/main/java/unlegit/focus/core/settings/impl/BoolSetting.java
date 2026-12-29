package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.util.function.Supplier;

public class BoolSetting extends Setting<Boolean> {

    private final boolean defaultValue;

    public BoolSetting(String label, boolean value) {
        this(label, value, () -> true);
    }

    public BoolSetting(String label, boolean value, Supplier<Boolean> visible) {
        super(label, value, visible);
        this.defaultValue = value;
    }

    public void toggle() {
        setValue(!getValue());
    }

    @Override
    public void reset() {
        setValue(defaultValue);
    }
}