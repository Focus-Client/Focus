package unlegit.focus.core.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.modules.impl.visual.ClickGuiModule;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.*;

public final class GuiDraw {

    private static CustomFontRenderer font;
    private static double fontScale = -1.0D;
    private static CustomFontRenderer rowFont;
    private static double rowFontScale = -1.0D;
    private static CustomFontRenderer iconFont;
    private static double iconFontScale = -1.0D;

    public static final Color TEXT_MUTED = new Color(0xAAAAAA);
    public static final Color TEXT_BRIGHT = new Color(0xDDDDDD);
    public static final Color TEXT_DIM = new Color(0x777777);
    public static final Color TRACK = new Color(70, 70, 70);
    public static final Color BOX_BG = new Color(20, 20, 20);

    private static final String ELLIPSIS = "...";

    private static final double[][] CLIP_STACK = new double[8][4];
    private static int clipDepth;

    private static ScaledResolution resolution;
    private static long resolutionFrame = -1L;

    private GuiDraw() {
    }

    public static CustomFontRenderer font() {
        double scale = ClickGuiModule.guiScale();

        if (font == null || fontScale != scale) {
            font = FontUtils.getFont(GuiMetrics.FONT, GuiMetrics.FONT_SIZE, (float) scale);
            fontScale = scale;
        }

        return font;
    }

    public static CustomFontRenderer rowFont() {
        double scale = ClickGuiModule.guiScale();

        if (rowFont == null || rowFontScale != scale) {
            rowFont = FontUtils.getFont(GuiMetrics.FONT, GuiMetrics.ROW_FONT_SIZE, (float) scale);
            rowFontScale = scale;
        }

        return rowFont;
    }

    public static CustomFontRenderer iconFont() {
        double scale = ClickGuiModule.guiScale();

        if (iconFont == null || iconFontScale != scale) {
            iconFont = FontUtils.getFont(GuiMetrics.ICON_FONT, GuiMetrics.ICON_FONT_SIZE, (float) scale);
            iconFontScale = scale;
        }

        return iconFont;
    }

    public static void pushClip(double left, double top, double right, double bottom) {
        if (clipDepth >= CLIP_STACK.length) {
            return;
        }

        if (clipDepth > 0) {
            double[] parent = CLIP_STACK[clipDepth - 1];

            left = Math.max(left, parent[0]);
            top = Math.max(top, parent[1]);
            right = Math.min(right, parent[2]);
            bottom = Math.min(bottom, parent[3]);
        }

        double[] clip = CLIP_STACK[clipDepth];

        clip[0] = left;
        clip[1] = top;
        clip[2] = right;
        clip[3] = bottom;

        clipDepth++;
        applyClip(clip);
    }

    public static void popClip() {
        if (clipDepth <= 0) {
            return;
        }

        clipDepth--;

        if (clipDepth == 0) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        } else {
            applyClip(CLIP_STACK[clipDepth - 1]);
        }
    }

    private static void applyClip(double[] clip) {
        ScaledResolution sr = resolution();
        int factor = sr.getScaleFactor();
        int x = (int) Math.floor(GuiScale.toScreenX(clip[0]) * factor);
        int y = (int) Math.floor((sr.getScaledHeight() - GuiScale.toScreenY(clip[3])) * factor);
        int width = (int) Math.max(0.0D, (GuiScale.toScreenX(clip[2]) - GuiScale.toScreenX(clip[0])) * factor);
        int height = (int) Math.max(0.0D, (GuiScale.toScreenY(clip[3]) - GuiScale.toScreenY(clip[1])) * factor);

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x, y, width, height);
    }

    private static ScaledResolution resolution() {
        long frame = GuiClock.frame();

        if (resolution == null || resolutionFrame != frame) {
            resolution = new ScaledResolution(Minecraft.getMinecraft());
            resolutionFrame = frame;
        }

        return resolution;
    }

    public static void fill(double x, double y, double right, double bottom, int argb) {
        Gui.drawRect(x, y, right, bottom, argb);
    }

    public static void accentTrack(double left, double top, double bottom, double alpha) {
        double start = top + GuiMetrics.PADDING;
        double end = bottom - GuiMetrics.PADDING;

        if (alpha < GuiMetrics.MIN_ALPHA || end - start < 0.5D) {
            return;
        }

        double x = Math.round(left);

        Render2DUtils.drawCenteredGradientRectVertical(x, Math.round(start),
                x + GuiMetrics.TRACK_WIDTH, Math.round(end),
                fade(GuiAccent.accentDarker().getRGB(), alpha * 0.35D),
                fade(GuiAccent.accentRgb(), alpha));
    }

    public static int fade(int argb, double opacity) {
        return ColorUtils.applyOpacity(argb, (float) opacity);
    }

    public static int mix(Color from, Color to, double amount) {
        return ColorUtils.interpolateColor(from, to, (float) amount);
    }

    public static int mix(int from, int to, double amount) {
        return ColorUtils.interpolateColor(from, to, (float) amount);
    }

    public static String trim(CustomFontRenderer font, String text, double maxWidth) {
        if (text == null) {
            return "";
        }

        if (font.getStringWidthF(text) <= maxWidth) {
            return text;
        }

        float ellipsis = font.getStringWidthF(ELLIPSIS);

        if (ellipsis > maxWidth) {
            return "";
        }

        float limit = (float) maxWidth - ellipsis;
        float width = 0.0F;
        int length = text.length();
        int cut = length;

        for (int i = 0; i < length; i++) {
            width += font.charWidthF(text.charAt(i));

            if (width > limit) {
                cut = i;
                break;
            }
        }

        return cut <= 0 ? ELLIPSIS : text.substring(0, cut) + ELLIPSIS;
    }

    public static double textY(CustomFontRenderer font, double rowY, double rowHeight) {
        return rowY + (rowHeight - font.getHeight()) / 2.0D;
    }

    public static double leftX(double left) {
        return left + 4.0D;
    }

    public static double centerX(double left, double width, double textWidth) {
        return left + (width - textWidth) / 2.0D;
    }

    public static void outline(double x, double y, double width, double height, double thickness, int argb) {
        double left = Math.round(x);
        double top = Math.round(y);
        double endX = left + Math.round(width);
        double endY = top + Math.round(height);
        double topEdge = top + thickness;
        double rightEdge = endX - thickness;
        double bottomEdge = endY - thickness;

        fill(left, top, endX, topEdge, argb);
        fill(left, bottomEdge, endX, endY, argb);
        fill(left, topEdge, left + thickness, bottomEdge, argb);
        fill(rightEdge, topEdge, endX, bottomEdge, argb);
    }
}
