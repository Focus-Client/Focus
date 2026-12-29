package unlegit.focus.core.gui.click.dropdown.setting;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.click.dropdown.DropdownSettingRow;
import unlegit.focus.core.settings.impl.NumberSetting;

import java.awt.Color;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DropdownNumberRow extends DropdownSettingRow {

    private static final Pattern MIN_WORD = Pattern.compile("\\bmin\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MAX_WORD = Pattern.compile("\\bmax\\b", Pattern.CASE_INSENSITIVE);
    private static final Color VALUE_MUTED = new Color(0x8A8A8A);
    private static final Color VALUE_BRIGHT = new Color(0xBEBEBE);

    private final NumberSetting number;
    private final List<DropdownSettingRow> siblings;

    private double hoverAnim;
    private boolean dragging;
    private boolean initialised;
    private double visualValue;

    public DropdownNumberRow(NumberSetting setting, List<DropdownSettingRow> siblings) {
        super(setting);
        this.number = setting;
        this.siblings = siblings;
    }

    @Override
    public void tick(int mouseX, int mouseY) {
        double target = number.getValue();

        if (!initialised) {
            visualValue = target;
            initialised = true;
        }

        boolean hovered = isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        visualValue = dragging ? target : GuiMetrics.approach(visualValue, target, GuiMetrics.VALUE_SPEED);

        this.height = GuiMetrics.ROW_HEIGHT;
    }

    @Override
    public void draw(int mouseX, int mouseY, double alpha) {
        alpha *= reveal;

        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        CustomFontRenderer font = GuiDraw.rowFont();

        String textValue = format(Math.round(number.getValue() * 100.0D) / 100.0D);
        double textY = GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT);
        double barX = barX();
        double barWidth = barWidth();

        double valueWidth = font.getStringWidthF(textValue) - 2.0D;
        double valueX = barX + barWidth - valueWidth;
        double labelWidth = valueX - barX - GuiMetrics.VALUE_GAP;
        String label = GuiDraw.trim(font, number.getLabel(), labelWidth);

        int textColor = GuiDraw.fade(GuiDraw.mix(GuiDraw.TEXT_MUTED, GuiDraw.TEXT_BRIGHT, hoverAnim), alpha);
        int valueColor = GuiDraw.fade(GuiDraw.mix(VALUE_MUTED, VALUE_BRIGHT, hoverAnim), alpha);

        if (!label.isEmpty()) {
            font.drawStringWithShadow(label, (float) barX + 0.5f, (float) textY, textColor);
        }

        font.drawStringWithShadow(textValue, (float) valueX, (float) textY, valueColor);

        double percent = GuiMetrics.clamp01(
                (visualValue - number.getMin()) / (number.getMax() - number.getMin()));
        double barY = y + GuiMetrics.ROW_HEIGHT - 2.0D;

        GuiDraw.fill(barX, barY, barX + barWidth, barY + 1, GuiDraw.fade(GuiDraw.TRACK.getRGB(), alpha));
        GuiDraw.fill(barX, barY, barX + barWidth * percent, barY + 1,
                GuiDraw.fade(GuiAccent.accentRgb(), alpha));
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 || !isHovered(mouseX, mouseY, GuiMetrics.ROW_HEIGHT)) {
            return;
        }

        dragging = true;
        updateValue(mouseX);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        if (state == 0) {
            dragging = false;
        }
    }

    @Override
    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (dragging) {
            updateValue(mouseX);
        }
    }

    private void updateValue(int mouseX) {
        double percent = Math.max(0.0D, Math.min(1.0D, (mouseX - barX()) / barWidth()));
        double min = number.getMin();
        double max = number.getMax();
        double step = number.getIncrement();
        double value = fixPrecision(Math.round((min + (max - min) * percent) / step) * step, step);

        // min/max pairing from euphoria's novoline click gui, made by yours truly.
        // -unlegit :>
        DropdownNumberRow paired = findPairedNumberRow();

        if (paired != null) {
            double pairedValue = paired.number.getValue();

            if (isLowerBoundLabel()) {
                value = Math.min(value, pairedValue);
            } else {
                value = Math.max(value, pairedValue);
            }
        }

        number.setValue(value);
    }

    private DropdownNumberRow findPairedNumberRow() {
        if (siblings == null) {
            return null;
        }

        String base = stripBoundPrefix(number.getLabel());

        if (base == null) {
            return null;
        }

        for (DropdownSettingRow row : siblings) {
            if (row != this && row instanceof DropdownNumberRow) {
                DropdownNumberRow other = (DropdownNumberRow) row;
                String otherBase = stripBoundPrefix(other.number.getLabel());

                if (otherBase != null && otherBase.equalsIgnoreCase(base)) {
                    return other;
                }
            }
        }

        return null;
    }

    private boolean isLowerBoundLabel() {
        return MIN_WORD.matcher(number.getLabel()).find();
    }

    private static String stripBoundPrefix(String label) {
        Matcher minMatcher = MIN_WORD.matcher(label);

        if (minMatcher.find()) {
            return normalizeLabel(minMatcher.replaceFirst(""));
        }

        Matcher maxMatcher = MAX_WORD.matcher(label);

        if (maxMatcher.find()) {
            return normalizeLabel(maxMatcher.replaceFirst(""));
        }

        return null;
    }

    private static String normalizeLabel(String label) {
        return label.replaceAll("\\s+", " ").trim();
    }

    private static double fixPrecision(double value, double step) {
        if (step >= 1.0D) {
            return Math.round(value);
        }

        double scale = Math.pow(10.0D, (int) Math.ceil(-Math.log10(step)));
        return Math.round(value * scale) / scale;
    }

    private String format(double value) {
        switch (number.getRepresentation()) {
            case INT:
                return String.valueOf(Math.round(value));
            case PERCENTAGE:
                return Math.round(value * 100.0D) + "%";
            case MILLISECONDS:
                return Math.round(value) + "ms";
            case DISTANCE:
                return value + "m";
            default:
                return String.valueOf(value);
        }
    }
}
