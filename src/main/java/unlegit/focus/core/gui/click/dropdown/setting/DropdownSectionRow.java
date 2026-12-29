package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.core.settings.impl.SectionSetting;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class DropdownSectionRow extends DropdownSettingRow {

    private final SectionSetting section;
    private final List<DropdownSettingRow> children = new ArrayList<>();

    private double hoverAnim;
    private double expandAnim;
    private double headerReveal = 1.0D;

    public DropdownSectionRow(SectionSetting setting) {
        super(setting);
        this.section = setting;

        for (Setting<?> child : setting.getChildren()) {
            DropdownSettingRow row = DropdownSettingRow.create(child, children);

            if (row != null) {
                children.add(row);
            }
        }
    }

    public List<DropdownSettingRow> childRows() {
        return children;
    }

    @Override
    public boolean isExpandable() {
        return true;
    }

    @Override
    public boolean isExpanded() {
        return section.getValue();
    }

    @Override
    public void setExpanded(boolean expanded) {
        section.setValue(expanded);
    }

    @Override
    public void tick(int mouseX, int mouseY) {
        boolean hovered = isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        expandAnim = GuiMetrics.approach(expandAnim, section.getValue() ? 1.0D : 0.0D,
                GuiMetrics.EXPAND_SPEED);

        double childX = x + GuiMetrics.PADDING * 2.0D;
        double childWidth = width - GuiMetrics.PADDING * 2.0D;
        double childY = y + GuiMetrics.ROW_HEIGHT;
        double total = 0.0D;

        for (DropdownSettingRow child : children) {
            if (!child.setting().isVisible()) {
                continue;
            }

            child.layout(childX, childY, childWidth);
            child.tick(mouseX, mouseY);

            total += child.height();
            childY += child.height();
        }

        this.height = GuiMetrics.ROW_HEIGHT + total * expandAnim;
    }

    @Override
    public void applyClip(double viewTop, double viewBottom) {
        double headerVisible = Math.min(y + GuiMetrics.ROW_HEIGHT, viewBottom) - Math.max(y, viewTop);
        headerReveal = GuiMetrics.clamp01(headerVisible / GuiMetrics.ROW_HEIGHT);

        for (DropdownSettingRow child : children) {
            if (child.setting().isVisible()) {
                child.applyClip(viewTop, viewBottom);
            }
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
        if (hoverAnim > 0.01D) {
            GuiDraw.fill(x, y, x + width, y + GuiMetrics.ROW_HEIGHT,
                    GuiDraw.fade(Color.WHITE.getRGB(), hoverAnim * 0.08D * alpha));
        }

        CustomFontRenderer font = GuiDraw.rowFont();
        String indicator = expandAnim > 0.5D ? "-" : "+";
        double indicatorWidth = font.getStringWidthF(indicator);
        String label = GuiDraw.trim(font, section.getLabel(),
                width - GuiMetrics.PADDING * 4.0D - indicatorWidth);

        int textColour = GuiDraw.fade(GuiDraw.mix(GuiDraw.TEXT_MUTED, GuiDraw.TEXT_BRIGHT, hoverAnim),
                alpha * headerReveal);
        double textY = GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT);

        font.drawStringWithShadow(label, (float) GuiDraw.leftX(x), (float) textY, textColour);

        int indicatorColour = GuiDraw.mix(
                GuiDraw.mix(GuiDraw.TEXT_DIM.getRGB(), GuiDraw.TEXT_MUTED.getRGB(), hoverAnim),
                GuiAccent.accentRgb(), expandAnim);

        font.drawStringWithShadow(indicator,
                (float) (x + width - 4.0D - GuiMetrics.PADDING - indicatorWidth), (float) textY,
                GuiDraw.fade(indicatorColour,
                        alpha * headerReveal * (1.0D - 4.0D * expandAnim * (1.0D - expandAnim))));

        if (expandAnim <= 0.005D) {
            return;
        }

        GuiDraw.accentTrack(x + GuiMetrics.PADDING,
                textY + font.getHeight() + GuiMetrics.PADDING, y + height,
                alpha * 0.55D * expandAnim * headerReveal);

        for (DropdownSettingRow child : children) {
            if (!child.setting().isVisible() || child.reveal() < GuiMetrics.MIN_ALPHA) {
                continue;
            }

            child.draw(mouseX, mouseY, alpha);
        }
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT)) {
            if (mouseButton == 0 || mouseButton == 1) {
                section.setValue(!section.getValue());
            }
            return;
        }

        if (expandAnim <= 0.5D) {
            return;
        }

        for (DropdownSettingRow child : children) {
            if (!child.setting().isVisible() || child.reveal() < 0.5D) {
                continue;
            }

            if (hovered(mouseX, mouseY, child.x(), child.width(), child.y(), child.height())) {
                child.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        for (DropdownSettingRow child : children) {
            child.mouseReleased(mouseX, mouseY, state);
        }
    }

    @Override
    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        for (DropdownSettingRow child : children) {
            child.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        }
    }
}
