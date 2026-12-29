package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.impl.MultiModeSetting;

import java.awt.Color;

public class DropdownMultiModeRow<T extends Enum<T>> extends DropdownSettingRow {

    private static final Color ITEM_DIM = new Color(0x999999);

    private final MultiModeSetting<T> mode;

    private boolean expanded;
    private double hoverAnim;
    private double expandAnim;
    private double headerReveal = 1.0D;
    private double[] itemHoverAnim;
    private double[] itemCheckAnim;
    private double[] itemReveal;
    private int[] itemSlots;

    public DropdownMultiModeRow(MultiModeSetting<T> setting) {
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
            itemCheckAnim = new double[values.length];
            itemReveal = new double[values.length];
            itemSlots = new int[values.length];
        }

        boolean hovered = isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        expandAnim = GuiMetrics.approach(expandAnim, expanded ? 1.0D : 0.0D, GuiMetrics.EXPAND_SPEED);

        double itemTop = y + GuiMetrics.ROW_HEIGHT;
        int slot = 0;

        if (expandAnim > 0.005D) {
            for (int i = 0; i < values.length; i++) {
                boolean visible = mode.isVisible(values[i]);
                boolean selected = mode.isSelected(values[i]);

                itemSlots[i] = visible ? slot : -1;

                if (!visible) {
                    itemHoverAnim[i] = 0.0D;
                    itemCheckAnim[i] = 0.0D;
                    continue;
                }

                boolean itemHovered = hovered(mouseX, mouseY, x, width,
                        itemTop + slot * GuiMetrics.ROW_HEIGHT, GuiMetrics.ROW_HEIGHT);

                itemHoverAnim[i] = GuiMetrics.approach(itemHoverAnim[i], itemHovered ? 1.0D : 0.0D,
                        GuiMetrics.HOVER_SPEED);
                itemCheckAnim[i] = GuiMetrics.approach(itemCheckAnim[i], selected ? 1.0D : 0.0D,
                        GuiMetrics.TOGGLE_SPEED);

                slot++;
            }
        } else {
            for (int i = 0; i < values.length; i++) {
                itemHoverAnim[i] = 0.0D;
                itemSlots[i] = -1;
            }
        }

        this.height = GuiMetrics.ROW_HEIGHT + slot * GuiMetrics.ROW_HEIGHT * expandAnim;
    }

    @Override
    public void applyClip(double viewTop, double viewBottom) {
        double headerVisible = Math.min(y + GuiMetrics.ROW_HEIGHT, viewBottom) - Math.max(y, viewTop);
        headerReveal = GuiMetrics.clamp01(headerVisible / GuiMetrics.ROW_HEIGHT);

        double itemTop = y + GuiMetrics.ROW_HEIGHT;

        for (int i = 0; i < itemReveal.length; i++) {
            int slot = itemSlots[i];

            if (slot < 0) {
                itemReveal[i] = 0.0D;
                continue;
            }

            double top = itemTop + slot * GuiMetrics.ROW_HEIGHT;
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
        String label = GuiDraw.trim(font, mode.getLabel(), maxTextWidth());

        font.drawStringWithShadow(label, (float) GuiDraw.leftX(x),
                (float) textY, GuiDraw.fade(GuiDraw.TEXT_BRIGHT.getRGB(), alpha * headerReveal));

        String icon = expanded ? "-" : "+";
        double iconWidth = font.getStringWidthF(icon);
        double iconX = x + width - GuiMetrics.PADDING * 2.0D - iconWidth;
        int iconColor = expanded ? GuiDraw.fade(GuiDraw.TEXT_MUTED.getRGB(), alpha * headerReveal) : textColor;

        font.drawStringWithShadow(icon, (float) iconX, (float) textY, iconColor);

        if (expandAnim <= 0.005D || itemSlots == null) {
            return;
        }

        double itemTop = y + GuiMetrics.ROW_HEIGHT;
        double drift = (1.0D - expandAnim) * GuiMetrics.ITEM_SLIDE;
        double itemHeight = GuiMetrics.ROW_HEIGHT;
        int accent = GuiAccent.accentRgb();
        int innerBg = GuiDraw.fade(GuiDraw.BOX_BG.getRGB(), alpha);

        for (int i = 0; i < values.length; i++) {
            int slot = itemSlots[i];

            if (slot < 0 || itemReveal[i] < GuiMetrics.MIN_ALPHA) {
                continue;
            }

            double itemAlpha = alpha * itemReveal[i];
            double targetY = itemTop + slot * GuiMetrics.ROW_HEIGHT + drift;

            double allowedWidth = width - GuiMetrics.OPTION_INDENT - GuiMetrics.PADDING * 4.0D
                    - GuiMetrics.BOX_SIZE - GuiMetrics.PADDING;
            String option = GuiDraw.trim(font, values[i].toString(), allowedWidth);

            double leftBound = x + GuiMetrics.OPTION_INDENT + 4.0D;
            double boxY = targetY + (itemHeight - GuiMetrics.BOX_SIZE) / 2.0D;

            GuiDraw.fill(leftBound, boxY, leftBound + GuiMetrics.BOX_SIZE, boxY + GuiMetrics.BOX_SIZE, innerBg);

            if (itemCheckAnim[i] > 0.01D) {
                GuiDraw.fill(leftBound, boxY, leftBound + GuiMetrics.BOX_SIZE, boxY + GuiMetrics.BOX_SIZE,
                        GuiDraw.fade(accent, itemCheckAnim[i] * itemAlpha));
            }

            int optionColor = GuiDraw.fade(GuiDraw.mix(ITEM_DIM, GuiDraw.TEXT_BRIGHT, itemHoverAnim[i]), itemAlpha);
            double optionX = leftBound + GuiMetrics.BOX_SIZE + GuiMetrics.PADDING * 2.0D;
            double optionY = targetY + (itemHeight - font.getHeight()) / 2.0D;

            font.drawStringWithShadow(option, (float) optionX, (float) optionY, optionColor);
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

        if (expandAnim <= 0.005D || itemSlots == null) {
            return;
        }

        double itemTop = y + GuiMetrics.ROW_HEIGHT;

        for (int i = 0; i < mode.getValues().length; i++) {
            int slot = itemSlots[i];

            if (slot < 0 || itemReveal[i] < 0.5D) {
                continue;
            }

            if (hovered(mouseX, mouseY, x, width, itemTop + slot * GuiMetrics.ROW_HEIGHT,
                    GuiMetrics.ROW_HEIGHT)) {
                mode.setIndex(i);
                return;
            }
        }
    }

    private double maxTextWidth() {
        return width - GuiMetrics.PADDING * 4.0D;
    }
}
