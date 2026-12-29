package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.util.function.Supplier;

public class StringSetting extends Setting<String> {

    private final String defaultValue;
    private final int maxLength;

    public StringSetting(String label, String value) {
        this(label, value, 64, () -> true);
    }

    public StringSetting(String label, String value, Supplier<Boolean> visible) {
        this(label, value, 64, visible);
    }

    public StringSetting(String label, String value, int maxLength, Supplier<Boolean> visible) {
        super(label, value, visible);
        this.defaultValue = value;
        this.maxLength = maxLength;
    }

    public int getMaxLength() {
        return maxLength;
    }

    @Override
    public void reset() {
        setValue(defaultValue);
    }
}