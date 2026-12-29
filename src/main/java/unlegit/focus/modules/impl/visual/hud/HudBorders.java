package unlegit.focus.modules.impl.visual.hud;

import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.modules.impl.visual.HudModule;

//panel borders but in hud
public final class HudBorders {

    private HudBorders() {
    }

    public static boolean enabled() {
        return HudModule.borders.getValue();
    }

    public static void panel(double x, double y, double width, double height, double headerHeight, double opacity) {
        if (!enabled()) {
            return;
        }

        GuiDraw.outline(x, y, width, height,
                GuiMetrics.OUTLINE_THICKNESS, GuiDraw.fade(GuiMetrics.OUTLINE, opacity));

        if (headerHeight > 0.0D) {
            GuiDraw.outline(x, y, width, headerHeight,
                    GuiMetrics.OUTLINE_THICKNESS, GuiDraw.fade(GuiAccent.accent().getRGB(), opacity));
        }
    }

    public static void panel(double x, double y, double width, double height, double headerHeight) {
        panel(x, y, width, height, headerHeight, 1.0D);
    }

    public static void box(double x, double y, double width, double height) {
        panel(x, y, width, height, 0.0D, 1.0D);
    }
}
