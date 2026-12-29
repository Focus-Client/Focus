package unlegit.focus.core.gui;

public final class GuiMetrics {

    public static final double PADDING = 2.0D;
    public static final double TOP_Y = 20.0D;

    public static final double COLUMN_GAP = 1.0D;
    public static final double COLUMN_WIDTH = 100.0D;

    public static final double HEADER_HEIGHT = 15.0D;
    public static final double ROW_HEIGHT = 14.0D;

    public static final int FONT_SIZE = 18;
    public static final String FONT = "focus";

    public static final int ROW_FONT_SIZE = 14;

    public static final String ICON_FONT = "icons";
    public static final int ICON_FONT_SIZE = 22;

    public static final double VALUE_GAP = 4.0D;
    public static final double OPTION_INDENT = 2.0D;

    public static final double BOX_SIZE = 4.0D;
    public static final double SWATCH_SIZE = 8.0D;

    public static final int OUTLINE = 0x555555;
    public static final double OUTLINE_THICKNESS = 1.0D;

    public static final double TRACK_WIDTH = 1.0D;

    public static final double HOVER_SPEED = 12.0D;
    public static final double ENABLE_SPEED = 10.0D;
    public static final double EXPAND_SPEED = 14.0D;
    public static final double TOGGLE_SPEED = 14.0D;
    public static final double VALUE_SPEED = 10.0D;
    public static final double SLIDER_SPEED = 12.0D;
    public static final double SCROLL_SPEED = 6.0D;
    public static final double OPEN_SPEED = 9.0D;
    public static final double CLOSE_SPEED = 18.0D;

    public static final double SCROLL_STEP = 24.0D;
    public static final double SCROLLBAR_WIDTH = 2.0D;
    public static final double BOTTOM_MARGIN = 12.0D;

    public static final double MIN_ALPHA = 0.05D;

    public static final double ITEM_SLIDE = 2.0D;

    public static final double STAGGER = 0.05D;
    public static final double SLIDE_OFFSET = -16.0D;

    private static final double SETTLE = 0.001D;

    private static final double MAX_FRAME = 50.0D;

    private GuiMetrics() {
    }

    public static double ease(double speedPerSecond) {
        double delta = Math.min(GuiClock.delta(), MAX_FRAME);

        return 1.0D - Math.exp(-speedPerSecond * delta / 1000.0D);
    }

    public static double approach(double current, double target, double speedPerSecond) {
        double next = current + (target - current) * ease(speedPerSecond);

        return Math.abs(target - next) < SETTLE ? target : next;
    }

    public static double clamp01(double value) {
        return value < 0.0D ? 0.0D : (value > 1.0D ? 1.0D : value);
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : (value > max ? max : value);
    }
}
