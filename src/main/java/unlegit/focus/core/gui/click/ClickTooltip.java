package unlegit.focus.core.gui.click;

import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.modules.Module;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public final class ClickTooltip {

    private static final Color TITLE = new Color(0xFFFFFF);
    private static final Color BODY = new Color(0xA8A8A8);
    private static final int BACKGROUND = 0xF0141414;
    private static final int OUTLINE = 0x555555;

    private static final double MAX_WIDTH = 132.0D;
    private static final double PADDING = 5.0D;
    private static final double TITLE_GAP = 3.0D;
    private static final double LINE_GAP = 1.0D;
    private static final double CURSOR_X = 9.0D;
    private static final double CURSOR_Y = 10.0D;
    private static final double SLIDE = 4.0D;
    private static final double EDGE = 2.0D;
    private static final double MIN_ALPHA = 0.02D;

    private final List<String> lines = new ArrayList<>();

    private Module target;
    private Module shown;
    private double anim;

    public void update(Module module) {
        target = module;

        if (module != null) {
            shown = module;
        }
    }

    public void tick() {
        anim = GuiMetrics.approach(anim, target != null ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);

        if (target == null && anim < MIN_ALPHA) {
            shown = null;
        }
    }

    public void draw(double mouseX, double mouseY, double alpha, double screenWidth, double screenHeight,
                     double guiScale) {
        double opacity = alpha * anim;

        if (shown == null || opacity < MIN_ALPHA) {
            return;
        }

        CustomFontRenderer titleFont = GuiDraw.font();
        CustomFontRenderer bodyFont = GuiDraw.rowFont();

        String title = GuiDraw.trim(titleFont, shown.getLabel(), MAX_WIDTH);
        double titleWidth = titleFont.getStringWidthF(title);
        double bodyWidth = wrap(bodyFont, shown.getDescription());

        double contentWidth = Math.min(MAX_WIDTH, Math.max(titleWidth, bodyWidth));
        double width = contentWidth + PADDING * 2.0D;
        double height = PADDING * 2.0D + titleFont.getHeight();

        if (!lines.isEmpty()) {
            height += TITLE_GAP + lines.size() * bodyFont.getHeight()
                    + (lines.size() - 1) * LINE_GAP;
        }

        double left = GuiScale.toLocalX(0.0D, screenWidth / 2.0D, guiScale);
        double right = GuiScale.toLocalX(screenWidth, screenWidth / 2.0D, guiScale);
        double top = GuiScale.toLocalY(0.0D, screenHeight / 2.0D, guiScale);
        double bottom = GuiScale.toLocalY(screenHeight, screenHeight / 2.0D, guiScale);

        double x = mouseX + CURSOR_X;
        double y = mouseY + CURSOR_Y - (1.0D - anim) * SLIDE;

        if (x + width > right - EDGE) {
            x = mouseX - CURSOR_X - width;
        }

        if (y + height > bottom - EDGE) {
            y = mouseY - CURSOR_Y - height;
        }

        x = GuiMetrics.clamp(x, left + EDGE, Math.max(left + EDGE, right - width - EDGE));
        y = GuiMetrics.clamp(y, top + EDGE, Math.max(top + EDGE, bottom - height - EDGE));

        GuiDraw.fill(x, y, x + width, y + height, GuiDraw.fade(BACKGROUND, opacity));
        GuiDraw.outline(x, y, width, height, GuiMetrics.OUTLINE_THICKNESS,
                GuiDraw.fade(OUTLINE, opacity));

        double textX = x + PADDING;

        titleFont.drawStringWithShadow(title, (float) textX, (float) (y + PADDING),
                GuiDraw.fade(TITLE.getRGB(), opacity));

        double lineY = y + PADDING + titleFont.getHeight() + TITLE_GAP;

        for (String line : lines) {
            bodyFont.drawStringWithShadow(line, (float) textX, (float) lineY,
                    GuiDraw.fade(BODY.getRGB(), opacity));
            lineY += bodyFont.getHeight() + LINE_GAP;
        }
    }

    private double wrap(CustomFontRenderer font, String text) {
        lines.clear();

        if (text == null || text.isEmpty()) {
            return 0.0D;
        }

        double widest = 0.0D;
        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;

            if (line.length() == 0 || font.getStringWidthF(candidate) <= MAX_WIDTH) {
                line.setLength(0);
                line.append(candidate);
                continue;
            }

            widest = Math.max(widest, addLine(font, line.toString()));
            line.setLength(0);
            line.append(word);
        }

        if (line.length() > 0) {
            widest = Math.max(widest, addLine(font, line.toString()));
        }

        return widest;
    }

    private double addLine(CustomFontRenderer font, String text) {
        String line = GuiDraw.trim(font, text, MAX_WIDTH);

        lines.add(line);

        return font.getStringWidthF(line);
    }
}
