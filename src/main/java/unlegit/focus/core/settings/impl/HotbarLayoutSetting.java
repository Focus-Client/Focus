package unlegit.focus.core.settings.impl;

import unlegit.focus.core.settings.Setting;

import java.util.Arrays;
import java.util.function.Supplier;

public class HotbarLayoutSetting extends Setting<int[]> {

    public static final int SLOT_COUNT = 9;

    private final int[] defaultValue;

    public HotbarLayoutSetting(int... defaultSlots) {
        super("Hotbar Layout", copyAndFix(defaultSlots), () -> true);
        this.defaultValue = copyAndFix(defaultSlots);
    }

    public HotbarLayoutSetting(Supplier<Boolean> visible, int... defaultSlots) {
        super("Hotbar Layout", copyAndFix(defaultSlots), visible);
        this.defaultValue = copyAndFix(defaultSlots);
    }

    private static int[] copyAndFix(int[] slots) {
        int[] fixed = new int[SLOT_COUNT];
        Arrays.fill(fixed, -1);
        if (slots != null) {
            int length = Math.min(slots.length, SLOT_COUNT);
            System.arraycopy(slots, 0, fixed, 0, length);
        }
        return fixed;
    }

    @Override
    public void setValue(int[] value) {
        super.setValue(copyAndFix(value));
    }

    public void setSlot(int index, int type) {
        if (index < 0 || index >= SLOT_COUNT) {
            return;
        }
        int[] copy = Arrays.copyOf(getValue(), SLOT_COUNT);
        copy[index] = type;
        super.setValue(copy);
    }

    @Override
    public void reset() {
        super.setValue(Arrays.copyOf(defaultValue, SLOT_COUNT));
    }
}
