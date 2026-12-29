package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.impl.ModeSetting;

public class DropdownModeRow<T> extends DropdownSettingRow {

    private final ModeSetting<T> mode;

    private boolean expanded;
    private double hoverAnim;
    private double expandAnim;
    private double headerReveal = 1.0D;
    private double[] itemHoverAnim;
    private double[] itemReveal;

    public DropdownModeRow(ModeSetting<T> setting) {
        super(setting);
        this.mode = setting;
    }

    @Override
    public boolean isExpandable() {
        return true;
    }

    @Override
    public boolean isExpanded() {
        return expanded;
    }

    @Override
    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    @Override
    public void tick(int mouseX, int mouseY) {
        T[] values = mode.getValues();

        if (itemHoverAnim == null || itemHoverAnim.length != values.length) {
            itemHoverAnim = new double[values.length];
            itemReveal = new double[values.length];
        }

        boolean hovered = isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        expandAnim = GuiMetrics.approach(expandAnim, expanded ? 1.0D : 0.0D, GuiMetrics.EXPAND_SPEED);

        double itemTop = y + GuiMetrics.ROW_HEIGHT;

        if (expandAnim > 0.005D) {
            for (int i = 0; i < values.length; i++) {
                boolean itemHovered = hovered(mouseX, mouseY, x, width,
                        itemTop + itemY(i), GuiMetrics.ROW_HEIGHT);

                itemHoverAnim[i] = GuiMetrics.approach(itemHoverAnim[i], itemHovered ? 1.0D : 0.0D,
                        GuiMetrics.HOVER_SPEED);
            }
        } else {
            for (int i = 0; i < values.length; i++) {
                itemHoverAnim[i] = 0.0D;
            }
        }

        this.height = GuiMetrics.ROW_HEIGHT + values.length * GuiMetrics.ROW_HEIGHT * expandAnim;
    }

    @Override
    public void applyClip(double viewTop, double viewBottom) {
        double headerVisible = Math.min(y + GuiMetrics.ROW_HEIGHT, viewBottom) - Math.max(y, viewTop);
        headerReveal = GuiMetrics.clamp01(headerVisible / GuiMetrics.ROW_HEIGHT);

        double itemTop = y + GuiMetrics.ROW_HEIGHT;

        for (int i = 0; i < itemReveal.length; i++) {
            double top = itemTop + itemY(i);
            double visible = Math.min(top + GuiMetrics.ROW_HEIGHT, viewBottom) - Math.max(top, viewTop);
            itemReveal[i] = GuiMetrics.clamp01(visible / GuiMetrics.ROW_HEIGHT);
        }
    }

    @Override
    public void draw(int mouseX, int mouseY, double alpha) {
        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        boolean clipped = expandAnim > 0.005D && expandAnim < 0.999D;

        if (clipped) {
            GuiDraw.pushClip(x, y, x + width, y + height);
        }

        try {
            drawContent(mouseX, mouseY, alpha);
        } finally {
            if (clipped) {
                GuiDraw.popClip();
            }
        }
    }

    private void drawContent(int mouseX, int mouseY, double alpha) {
        T[] values = mode.getValues();
        CustomFontRenderer font = GuiDraw.rowFont();
        int textColor = GuiDraw.fade(GuiDraw.mix(GuiDraw.TEXT_MUTED, GuiDraw.TEXT_BRIGHT, hoverAnim),
                alpha * headerReveal);
        double textY = GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT);

        String combined = GuiDraw.trim(font, mode.getLabel() + ": " + mode.getValue(), maxTextWidth());

        font.drawStringWithShadow(combined, (float) GuiDraw.leftX(x), (float) textY, textColor);

        if (expandAnim <= 0.005D) {
            return;
        }

        double itemTop = y + GuiMetrics.ROW_HEIGHT;
        double drift = (1.0D - expandAnim) * GuiMetrics.ITEM_SLIDE;
        int selected = mode.index();
        int accent = GuiAccent.accentRgb();

        for (int i = 0; i < values.length; i++) {
            double reveal = itemReveal[i];

            if (reveal < GuiMetrics.MIN_ALPHA) {
                continue;
            }

            int color = i == selected
                    ? accent
                    : GuiDraw.mix(GuiDraw.TEXT_DIM, GuiDraw.TEXT_MUTED, itemHoverAnim[i]);

            String option = GuiDraw.trim(font, values[i].toString(), maxOptionTextWidth());
            double optionX = GuiDraw.leftX(x + GuiMetrics.OPTION_INDENT);

            font.drawStringWithShadow(option, (float) optionX,
                    (float) (itemTop + itemY(i) + drift + GuiDraw.textY(font, 0.0D, GuiMetrics.ROW_HEIGHT)),
                    GuiDraw.fade(color, alpha * reveal));
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT)) {
            if (mouseButton == 0 || mouseButton == 1) {
                expanded = !expanded;
            }
            return;
        }

        if (expandAnim <= 0.005D || itemReveal == null) {
            return;
        }

        double itemTop = y + GuiMetrics.ROW_HEIGHT;

        for (int i = 0; i < mode.getValues().length; i++) {
            if (itemReveal[i] < 0.5D) {
                continue;
            }

            if (hovered(mouseX, mouseY, x, width, itemTop + itemY(i), GuiMetrics.ROW_HEIGHT)) {
                mode.setIndex(i);
                return;
            }
        }
    }

    private double itemY(int index) {
        return index * GuiMetrics.ROW_HEIGHT;
    }

    private double maxTextWidth() {
        return width - GuiMetrics.PADDING * 4.0D;
    }

    private double maxOptionTextWidth() {
        return maxTextWidth() - GuiMetrics.OPTION_INDENT;
    }
}
