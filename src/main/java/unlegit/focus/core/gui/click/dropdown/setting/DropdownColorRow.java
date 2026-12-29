package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.impl.ColorSetting;

import java.awt.Color;

public class DropdownColorRow extends DropdownSettingRow {

    private static final int SLIDER_COUNT = 4;
    private static final int HUE = 0;
    private static final int SATURATION = 1;
    private static final int BRIGHTNESS = 2;
    private static final int OPACITY = 3;

    private final ColorSetting color;
    private final double[] sliderAnim = new double[SLIDER_COUNT];
    private final double[] sliderReveal = new double[SLIDER_COUNT];

    private double hue;
    private double saturation;
    private double brightness;
    private double opacity;

    private double hoverAnim;
    private double expandAnim;
    private double headerReveal = 1.0D;

    private boolean dragging;
    private boolean expanded;
    private boolean initialised;

    private int activeSlider = -1;

    public DropdownColorRow(ColorSetting setting) {
        super(setting);
        this.color = setting;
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
        syncFromProperty();

        boolean hovered = isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        expandAnim = GuiMetrics.approach(expandAnim, expanded ? 1.0D : 0.0D, GuiMetrics.EXPAND_SPEED);

        if (dragging) {
            sliderAnim[activeSlider] = sliderTarget(activeSlider);
        } else {
            for (int i = 0; i < SLIDER_COUNT; i++) {
                sliderAnim[i] = GuiMetrics.approach(sliderAnim[i], sliderTarget(i), GuiMetrics.SLIDER_SPEED);
            }
        }

        this.height = GuiMetrics.ROW_HEIGHT + SLIDER_COUNT * GuiMetrics.ROW_HEIGHT * expandAnim;
    }

    @Override
    public void applyClip(double viewTop, double viewBottom) {
        double headerVisible = Math.min(y + GuiMetrics.ROW_HEIGHT, viewBottom) - Math.max(y, viewTop);
        headerReveal = GuiMetrics.clamp01(headerVisible / GuiMetrics.ROW_HEIGHT);

        double sliderTop = y + GuiMetrics.ROW_HEIGHT;

        for (int i = 0; i < SLIDER_COUNT; i++) {
            double top = sliderTop + sliderY(i);
            double visible = Math.min(top + GuiMetrics.ROW_HEIGHT, viewBottom) - Math.max(top, viewTop);
            sliderReveal[i] = GuiMetrics.clamp01(visible / GuiMetrics.ROW_HEIGHT);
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
        CustomFontRenderer font = GuiDraw.rowFont();
        double headerAlpha = alpha * headerReveal;

        if (headerAlpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        double textY = GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT);
        int textColor = GuiDraw.fade(GuiDraw.mix(GuiDraw.TEXT_MUTED, GuiDraw.TEXT_BRIGHT, hoverAnim), headerAlpha);

        String label = GuiDraw.trim(font, color.getLabel(),
                width - GuiMetrics.PADDING * 4.0D - GuiMetrics.SWATCH_SIZE);

        double startX = x + 4.0D;
        font.drawStringWithShadow(label, (float) startX, (float) textY, textColor);

        Color current = currentColor();
        double swatchX = startX + font.getStringWidthF(label) + GuiMetrics.PADDING;
        double swatchY = y + (GuiMetrics.ROW_HEIGHT - GuiMetrics.SWATCH_SIZE) / 2.0D;

        GuiDraw.fill(swatchX, swatchY, swatchX + GuiMetrics.SWATCH_SIZE, swatchY + GuiMetrics.SWATCH_SIZE,
                GuiDraw.fade(current.getRGB(), headerAlpha));

        if (expandAnim <= 0.005D) {
            return;
        }

        double sliderTop = y + GuiMetrics.ROW_HEIGHT;
        double drift = (1.0D - expandAnim) * GuiMetrics.ITEM_SLIDE;

        drawSlider(sliderTop + sliderY(HUE) + drift, Color.HSBtoRGB((float) hue, 1.0F, 1.0F), HUE, alpha);
        drawSlider(sliderTop + sliderY(SATURATION) + drift,
                Color.HSBtoRGB((float) hue, (float) saturation, 1.0F), SATURATION, alpha);
        drawSlider(sliderTop + sliderY(BRIGHTNESS) + drift,
                Color.HSBtoRGB((float) hue, (float) saturation, (float) brightness), BRIGHTNESS, alpha);
        drawSlider(sliderTop + sliderY(OPACITY) + drift, current.getRGB(), OPACITY, alpha);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0) {
            return;
        }

        if (expandAnim > 0.005D) {
            double sliderTop = y + GuiMetrics.ROW_HEIGHT;
            int slot = (int) Math.floor((mouseY - sliderTop) / GuiMetrics.ROW_HEIGHT);

            if (slot >= 0 && slot < SLIDER_COUNT && sliderReveal[slot] > 0.5D
                    && hovered(mouseX, mouseY, x, width, sliderTop + slot * GuiMetrics.ROW_HEIGHT,
                    GuiMetrics.ROW_HEIGHT)) {
                dragging = true;
                activeSlider = slot;
                updateValue(mouseX);
                return;
            }
        }

        if (isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT)) {
            expanded = !expanded;
        }
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        if (state == 0) {
            dragging = false;
            activeSlider = -1;
        }
    }

    @Override
    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (dragging) {
            updateValue(mouseX);
        }
    }

    private void drawSlider(double rowY, int color, int index, double alpha) {
        alpha *= sliderReveal[index];

        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        double barX = barX();
        double barWidth = barWidth();
        double barY = rowY + GuiMetrics.ROW_HEIGHT - 3.0D;

        GuiDraw.fill(barX, barY, barX + barWidth, barY + 1, GuiDraw.fade(GuiDraw.TRACK.getRGB(), alpha));
        GuiDraw.fill(barX, barY, barX + barWidth * sliderAnim[index], barY + 1,
                GuiDraw.fade(color | 0xFF000000, alpha));
    }

    /** Final (fully expanded) vertical offset of slider {@code index}. */
    private double sliderY(int index) {
        return index * GuiMetrics.ROW_HEIGHT;
    }

    private double sliderTarget(int index) {
        switch (index) {
            case HUE:
                return hue;
            case SATURATION:
                return saturation;
            case BRIGHTNESS:
                return brightness;
            default:
                return opacity;
        }
    }

    private void syncFromProperty() {
        int stored = color.getValue();

        if (!initialised) {
            applyFromRgba(stored);
            initialised = true;

            sliderAnim[HUE] = this.hue;
            sliderAnim[SATURATION] = this.saturation;
            sliderAnim[BRIGHTNESS] = this.brightness;
            sliderAnim[OPACITY] = this.opacity;
            return;
        }

        if (stored != toRgba()) {
            applyFromRgba(stored);
        }
    }

    private void applyFromRgba(int rgba) {
        Color parsed = new Color(rgba, true);
        float[] hsb = Color.RGBtoHSB(parsed.getRed(), parsed.getGreen(), parsed.getBlue(), null);

        this.hue = hsb[0];
        this.saturation = hsb[1];
        this.brightness = hsb[2];
        this.opacity = parsed.getAlpha() / 255.0D;
    }

    private Color currentColor() {
        int rgb = Color.HSBtoRGB((float) hue, (float) saturation, (float) brightness);

        return new Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255,
                Math.round((float) (opacity * 255.0D)));
    }

    private int toRgba() {
        return currentColor().getRGB();
    }

    private void updateValue(int mouseX) {
        double percent = GuiMetrics.clamp01((mouseX - barX()) / barWidth());

        switch (activeSlider) {
            case HUE:
                hue = percent;
                break;
            case SATURATION:
                saturation = percent;
                break;
            case BRIGHTNESS:
                brightness = percent;
                break;
            case OPACITY:
                opacity = percent;
                break;
            default:
                return;
        }

        color.setValue(toRgba());
    }
}
