package unlegit.focus.core.gui;

import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.datatypes.tuples.Pair;

import java.awt.*;

public final class GuiAccent {

    private static final long STALE_NS = 8_000_000L;

    private static long frame = -1L;
    private static long refreshedAt;
    private static Color accent = new Color(161, 82, 230);
    private static Color darker = accent.darker();
    private static Color darkest = darker.darker();

    private GuiAccent() {
    }

    private static void refresh() {
        long current = GuiClock.frame();
        long now = System.nanoTime();

        if (current == frame && now - refreshedAt < STALE_NS) {
            return;
        }

        frame = current;
        refreshedAt = now;
        accent = ColorUtils.getColor();

        Pair<Color, Color> shades = ColorUtils.getPanelShades();
        darker = shades.getFirst();
        darkest = shades.getSecond();
    }

    public static Color accent() {
        refresh();
        return accent;
    }

    public static Color accentDarker() {
        refresh();
        return darker;
    }

    public static Color accentDarkest() {
        refresh();
        return darkest;
    }

    public static int accentRgb() {
        refresh();
        return accent.getRGB();
    }
}
