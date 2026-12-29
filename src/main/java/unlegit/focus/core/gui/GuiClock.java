package unlegit.focus.core.gui;

public final class GuiClock {

    private static long lastTick;
    private static double delta;
    private static long frame;

    private GuiClock() {
    }

    public static void tick() {
        long now = System.nanoTime();

        if (lastTick == 0L) {
            lastTick = now;
            delta = 0.0D;
            frame++;
            return;
        }

        delta = Math.min(100.0D, (now - lastTick) / 1_000_000.0D);
        lastTick = now;
        frame++;
    }

    public static void reset() {
        lastTick = 0L;
        delta = 0.0D;
    }

    public static double delta() {
        return delta;
    }

    public static long frame() {
        if (lastTick == 0L) {
            tick();
        }

        return frame;
    }
}
