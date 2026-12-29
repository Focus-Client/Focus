package unlegit.focus.modules.impl.visual.hud;

import net.minecraft.client.gui.Gui;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.utilities.impl.render.Render2DUtils;

public interface HudPanel extends HudElement {

    default void panelHeader(CustomFontRenderer font, String title) {
        panelHeader(font, title, getWidth(), getHeaderHeight(),
                GuiAccent.accentDarker().getRGB(), GuiAccent.accentDarkest().getRGB(), 0xFFFFFFFF);
    }

    default void panelHeader(CustomFontRenderer font, String title,
                             int edgeColor, int centerColor, int titleColor) {
        panelHeader(font, title, getWidth(), getHeaderHeight(), edgeColor, centerColor, titleColor);
    }

    default void panelHeader(CustomFontRenderer font, String title, double width, double height,
                             int edgeColor, int centerColor, int titleColor) {
        panelGradient(0.0D, 0.0D, width, height, edgeColor, centerColor);
        panelTitle(font, title, width, height, titleColor);
    }

    default void panelHeader(double width, double height, int edgeColor, int centerColor) {
        panelGradient(0.0D, 0.0D, width, height, edgeColor, centerColor);
    }

    default void panelGradient(double left, double top, double right, double bottom,
                               int edgeColor, int centerColor) {
        Render2DUtils.drawCenteredGradientRect(left, top, right, bottom, edgeColor, centerColor);
    }

    default void panelTitle(CustomFontRenderer font, String title, double width, double height, int color) {
        if (font == null || (color >>> 24) < 5) {
            return;
        }

        font.drawStringWithShadow(title, (float) (width - font.getStringWidthF(title)) / 2.0F,
                (float) (height - font.getHeight()) / 2.0F, color);
    }

    default void panelBody() {
        Gui.drawRect(0.0D, getHeaderHeight(), getWidth(), getHeight(), BgColors.MAIN.getRGB());
    }

    default void panelBorder() {
        panelBorder(getWidth(), getHeight(), getHeaderHeight(), 1.0D);
    }

    default void panelBorder(double width, double height, double headerHeight, double opacity) {
        HudBorders.panel(0.0D, 0.0D, width, height, headerHeight, opacity);
    }

    double getWidth();

    double getHeight();

    double getHeaderHeight();
}
