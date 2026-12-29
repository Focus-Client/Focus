package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.awt.*;
import java.util.function.Supplier;

public class ColorSetting extends Setting<Integer> {

    private final int defaultValue;
    private final boolean rainbow;
    private final Supplier<Boolean> rainbowVisible;

    public ColorSetting(String label, int value) {
        this(label, value, () -> true, false, () -> false);
    }

    public ColorSetting(String label, int value, Supplier<Boolean> visible) {
        this(label, value, visible, false, () -> false);
    }

    public ColorSetting(String label, int value, boolean rainbow, Supplier<Boolean> rainbowVisible) {
        this(label, value, () -> true, rainbow, rainbowVisible);
    }

    public ColorSetting(String label, int value, Supplier<Boolean> visible, boolean rainbow, Supplier<Boolean> rainbowVisible) {
        super(label, value, visible);
        this.defaultValue = value;
        this.rainbow = rainbow;
        this.rainbowVisible = rainbowVisible;
    }

    public static ColorSetting fromRGB(String label, int red, int green, int blue) {
        return new ColorSetting(label, new Color(red, green, blue).getRGB());
    }

    public static ColorSetting fromHSB(String label, float hue, float saturation, float brightness) {
        return new ColorSetting(label, Color.HSBtoRGB(hue, saturation, brightness));
    }

    public boolean isRainbow() {
        return rainbow && rainbowVisible.get();
    }

    public void setRed(int red) {
        setValue(new Color(clampChannel(red), getGreen(), getBlue()).getRGB());
    }

    public void setGreen(int green) {
        setValue(new Color(getRed(), clampChannel(green), getBlue()).getRGB());
    }

    public void setBlue(int blue) {
        setValue(new Color(getRed(), getGreen(), clampChannel(blue)).getRGB());
    }

    public void setAlpha(int alpha) {
        setValue(new Color(getRed(), getGreen(), getBlue(), clampChannel(alpha)).getRGB());
    }

    public int getRed() {
        return getColor().getRed();
    }

    public int getGreen() {
        return getColor().getGreen();
    }

    public int getBlue() {
        return getColor().getBlue();
    }

    public int getAlpha() {
        return getColor().getAlpha();
    }

    public Color getColor() {
        return new Color(getValue());
    }

    public float getHue() {
        return Color.RGBtoHSB(getRed(), getGreen(), getBlue(), null)[0];
    }

    private static int clampChannel(int value) {
        return value < 0 ? 0 : (value > 255 ? 255 : value);
    }

    @Override
    public void reset() {
        setValue(defaultValue);
    }
}