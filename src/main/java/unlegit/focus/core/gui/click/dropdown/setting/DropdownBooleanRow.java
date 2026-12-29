package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.impl.BoolSetting;

public class DropdownBooleanRow extends DropdownSettingRow {

    private final BoolSetting bool;

    private double hoverAnim;
    private double checkAnim;

    public DropdownBooleanRow(BoolSetting setting) {
        super(setting);
        this.bool = setting;
    }

    @Override
    public void tick(int mouseX, int mouseY) {
        boolean hovered = isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        checkAnim = GuiMetrics.approach(checkAnim, bool.getValue() ? 1.0D : 0.0D, GuiMetrics.TOGGLE_SPEED);

        this.height = GuiMetrics.ROW_HEIGHT;
    }

    @Override
    public void draw(int mouseX, int mouseY, double alpha) {
        alpha *= reveal;

        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        CustomFontRenderer font = GuiDraw.rowFont();
        double sidePadding = GuiMetrics.PADDING * 2.0D;
        double maxLabelWidth = width - sidePadding * 2.0D - GuiMetrics.BOX_SIZE - GuiMetrics.PADDING;
        String label = GuiDraw.trim(font, bool.getLabel(), maxLabelWidth);

        double leftBound = x + 4.0D;
        double boxY = y + (GuiMetrics.ROW_HEIGHT - GuiMetrics.BOX_SIZE) / 2.0D;

        GuiDraw.fill(leftBound, boxY, leftBound + GuiMetrics.BOX_SIZE, boxY + GuiMetrics.BOX_SIZE,
                GuiDraw.fade(GuiDraw.BOX_BG.getRGB(), alpha));

        if (checkAnim > 0.01D) {
            GuiDraw.fill(leftBound, boxY, leftBound + GuiMetrics.BOX_SIZE, boxY + GuiMetrics.BOX_SIZE,
                    GuiDraw.fade(GuiAccent.accentRgb(), checkAnim * alpha));
        }

        int textColor = GuiDraw.fade(GuiDraw.mix(GuiDraw.TEXT_MUTED, GuiDraw.TEXT_BRIGHT, hoverAnim), alpha);

        font.drawStringWithShadow(label, (float) (leftBound + GuiMetrics.BOX_SIZE + GuiMetrics.PADDING * 2.0D),
                (float) GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT), textColor);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton == 0 && isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT)) {
            bool.toggle();
        }
    }
}
