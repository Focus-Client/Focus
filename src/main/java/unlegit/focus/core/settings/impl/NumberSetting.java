package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.util.function.Supplier;

public class NumberSetting extends Setting<Double> {

    private final double defaultValue;
    private final double min;
    private final double max;
    private final double increment;
    private final Representation representation;

    public NumberSetting(String label, double value, double min, double max, double increment) {
        this(label, value, min, max, increment, () -> true, Representation.DOUBLE);
    }

    public NumberSetting(String label, double value, double min, double max, double increment, Supplier<Boolean> visible) {
        this(label, value, min, max, increment, visible, Representation.DOUBLE);
    }

    public NumberSetting(String label, double value, double min, double max, double increment, Representation representation) {
        this(label, value, min, max, increment, () -> true, representation);
    }

    public NumberSetting(String label, double value, double min, double max, double increment, Supplier<Boolean> visible, Representation representation) {
        super(label, clamp(value, min, max), visible);
        this.defaultValue = clamp(value, min, max);
        this.min = min;
        this.max = max;
        this.increment = increment;
        this.representation = representation;
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }

    @Override
    public void setValue(Double value) {
        if (value == null) {
            return;
        }

        super.setValue(clamp(value, min, max));
    }

    public void increment() {
        setValue(getValue() + increment);
    }

    public void decrement() {
        setValue(getValue() - increment);
    }

    public String getFormattedValue() {
        return representation.format(getValue());
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    public double getIncrement() {
        return increment;
    }

    public Representation getRepresentation() {
        return representation;
    }

    @Override
    public void reset() {
        setValue(defaultValue);
    }
}