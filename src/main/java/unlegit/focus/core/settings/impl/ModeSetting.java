package unlegit.focus.core.settings.impl;

import lombok.Getter;
import unlegit.focus.core.settings.Setting;

import java.util.Arrays;
import java.util.function.Supplier;


//string enum magic because scripts cant use java enums unless i pull a 'translation layer' out of my ass
public class ModeSetting<T> extends Setting<T> {

    @Getter
    private final T[] values;
    private final T defaultValue;

    public ModeSetting(String label, T value) {
        this(label, value, () -> true);
    }

    public ModeSetting(String label, T value, Supplier<Boolean> visible) {
        this(label, value, enumValues(value), visible);
    }

    private ModeSetting(String label, T value, T[] values, Supplier<Boolean> visible) {
        super(label, value, visible);
        this.values = values;
        this.defaultValue = value;
    }

    public static ModeSetting<String> text(String label, String value, String... modes) {
        return text(label, () -> true, value, modes);
    }

    public static ModeSetting<String> text(String label, Supplier<Boolean> visible, String value, String... modes) {
        String[] values = modes.length == 0 ? new String[]{value} : modes.clone();
        int index = Arrays.asList(values).indexOf(value);

        if (index < 0) {
            throw new IllegalArgumentException("'" + value + "' is not one of the modes of '" + label + "'");
        }

        return new ModeSetting<>(label, values[index], values, visible);
    }

    @SuppressWarnings("unchecked")
    private static <T> T[] enumValues(T value) {
        if (!(value instanceof Enum<?> constant)) {
            throw new IllegalArgumentException("use ModeSetting.text for non enum modes");
        }

        return (T[]) constant.getDeclaringClass().getEnumConstants();
    }

    public int index() {
        T value = getValue();

        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }

        return 0;
    }

    public void setIndex(int index) {
        setValue(values[index]);
    }

    public void cycle() {
        setIndex((index() + 1) % values.length);
    }

    public static String nameOf(Object value) {
        return String.valueOf(value);
    }

    public String getName() {
        return nameOf(getValue());
    }

    public String[] getNames() {
        String[] names = new String[values.length];

        for (int i = 0; i < values.length; i++) {
            names[i] = nameOf(values[i]);
        }

        return names;
    }

    public boolean setByName(String name) {
        for (T value : values) {
            if (nameOf(value).equalsIgnoreCase(name)) {
                setValue(value);
                return true;
            }
        }

        return false;
    }

    @Override
    public void reset() {
        setValue(defaultValue);
    }
}
