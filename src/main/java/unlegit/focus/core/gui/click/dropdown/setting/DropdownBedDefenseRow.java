package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.BedDefensePanel;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.impl.BedDefenseSetting;

public class DropdownBedDefenseRow extends DropdownSettingRow {

    private final BedDefenseSetting defenses;

    public DropdownBedDefenseRow(BedDefenseSetting setting) {
        super(setting);
        this.defenses = setting;
    }

    @Override
    public void tick(int mouseX, int mouseY) {
        this.height = GuiMetrics.ROW_HEIGHT;
    }

    @Override
    public void draw(int mouseX, int mouseY, double alpha) {
        alpha *= reveal;

        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        CustomFontRenderer font = GuiDraw.rowFont();
        double textY = GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT);
        String label = GuiDraw.trim(font, defenses.getLabel(), width - GuiMetrics.PADDING * 4.0D);

        font.drawStringWithShadow(label, (float) GuiDraw.leftX(x),
                (float) textY, GuiDraw.fade(GuiDraw.TEXT_BRIGHT.getRGB(), alpha));
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT) && (mouseButton == 0 || mouseButton == 1)) {
            BedDefensePanel.request(defenses);
        }
    }
}
