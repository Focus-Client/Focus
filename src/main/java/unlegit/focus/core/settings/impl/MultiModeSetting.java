package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.util.*;
import java.util.function.Supplier;

public class MultiModeSetting<T extends Enum<T>> extends Setting<List<T>> {

    private final T[] values;
    private final List<T> defaultValue;
    private final Map<T, Supplier<Boolean>> visibility = new LinkedHashMap<>();

    @SafeVarargs
    public MultiModeSetting(String label, T... values) {
        this(label, () -> true, values);
    }

    @SafeVarargs
    public MultiModeSetting(String label, Supplier<Boolean> visible, T... values) {
        super(label, new ArrayList<>(Arrays.asList(values)), visible);

        if (values.length == 0) {
            throw new IllegalArgumentException("MultiModeSetting requires at least one value");
        }

        this.values = resolveValues(values[0]);
        this.defaultValue = new ArrayList<>(this.getValue());
    }

    @SafeVarargs
    public static <T extends Enum<T>> T[] resolveValues(T... values) {
        return (T[]) values[0].getDeclaringClass().getEnumConstants();
    }

    public MultiModeSetting<T> depend(T value, Supplier<Boolean> visible) {
        visibility.put(value, visible);
        return this;
    }

    public boolean isVisible(T value) {
        Supplier<Boolean> supplier = visibility.get(value);
        return supplier == null || supplier.get();
    }

    public T[] getValues() {
        return values;
    }

    public boolean isSelected(T value) {
        return getValue().contains(value);
    }

    public void toggle(T value) {
        List<T> selected = new ArrayList<>(getValue());

        if (!selected.remove(value)) {
            selected.add(value);
        }

        setValue(selected);
    }

    public void setIndex(int index) {
        toggle(values[index]);
    }

    @Override
    public void reset() {
        setValue(new ArrayList<>(defaultValue));
    }
}