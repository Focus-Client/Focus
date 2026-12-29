package unlegit.focus.core.gui.click.dropdown;

import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownBedDefenseRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownBooleanRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownColorRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownHotbarRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownModeRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownMultiModeRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownNumberRow;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownSectionRow;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.core.settings.impl.BedDefenseSetting;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ColorSetting;
import unlegit.focus.core.settings.impl.HotbarLayoutSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.MultiModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;

import java.util.List;

public abstract class DropdownSettingRow {

    protected final Setting<?> setting;

    protected double x;
    protected double y;
    protected double width;
    protected double height;

    protected double reveal = 1.0D;

    protected DropdownSettingRow(Setting<?> setting) {
        this.setting = setting;
        this.height = GuiMetrics.ROW_HEIGHT;
    }

    public Setting<?> setting() {
        return setting;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    public void layout(double x, double y, double width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    public boolean isExpandable() {
        return false;
    }

    public boolean isExpanded() {
        return false;
    }

    public void setExpanded(boolean expanded) {
    }

    public void applyClip(double viewTop, double viewBottom) {
        double visible = Math.min(y + height, viewBottom) - Math.max(y, viewTop);

        reveal = GuiMetrics.clamp01(visible / Math.max(1.0D, height));
    }

    public double reveal() {
        return reveal;
    }

    public abstract void tick(int mouseX, int mouseY);

    public abstract void draw(int mouseX, int mouseY, double alpha);

    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
    }

    public void mouseReleased(int mouseX, int mouseY, int state) {
    }

    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
    }

    protected boolean isHovered(int mouseX, int mouseY, double rowHeight) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + rowHeight;
    }

    protected static boolean hovered(int mouseX, int mouseY, double left, double width,
                                     double top, double height) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= top + height;
    }

    protected double barX() {
        return x + GuiMetrics.PADDING * 2.0D;
    }

    protected double barWidth() {
        return width - GuiMetrics.PADDING * 4.0D;
    }

    public static DropdownSettingRow create(Setting<?> setting, List<DropdownSettingRow> siblings) {
        if (setting instanceof SectionSetting) {
            return new DropdownSectionRow((SectionSetting) setting);
        }

        if (setting instanceof BoolSetting) {
            return new DropdownBooleanRow((BoolSetting) setting);
        }

        if (setting instanceof ColorSetting) {
            return new DropdownColorRow((ColorSetting) setting);
        }

        if (setting instanceof NumberSetting) {
            return new DropdownNumberRow((NumberSetting) setting, siblings);
        }

        if (setting instanceof ModeSetting) {
            return createMode((ModeSetting<?>) setting);
        }

        if (setting instanceof MultiModeSetting) {
            return createMultiMode((MultiModeSetting<?>) setting);
        }

        if (setting instanceof HotbarLayoutSetting) {
            return new DropdownHotbarRow((HotbarLayoutSetting) setting);
        }

        if (setting instanceof BedDefenseSetting) {
            return new DropdownBedDefenseRow((BedDefenseSetting) setting);
        }

        return null;
    }

    private static <T> DropdownModeRow<T> createMode(ModeSetting<T> setting) {
        return new DropdownModeRow<>(setting);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Enum<T>> DropdownMultiModeRow<T> createMultiMode(MultiModeSetting<?> setting) {
        return new DropdownMultiModeRow<>((MultiModeSetting<T>) setting);
    }
}
