package unlegit.focus.core.settings.impl;

import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.utilities.impl.client.KeyUtils;

import java.util.function.Supplier;

public class BindSetting extends Setting<Integer> {

    private final int defaultValue;

    public BindSetting(String label) {
        this(label, Keyboard.KEY_NONE, () -> true);
    }

    public BindSetting(String label, int value) {
        this(label, value, () -> true);
    }

    public BindSetting(String label, int value, Supplier<Boolean> visible) {
        super(label, value, visible);
        this.defaultValue = value;
    }

    public void bind(int key) {
        setValue(KeyUtils.getBindableKey(key));
    }

    public boolean isBound() {
        return getValue() != Keyboard.KEY_NONE;
    }

    public String getKeyName() {
        return KeyUtils.getKeyName(getValue());
    }

    @Override
    public void reset() {
        setValue(defaultValue);
    }
}