package unlegit.focus.utilities.impl.render;

public final class MinecraftAlphaUtils {

    private static float alpha = 1.0F;

    private MinecraftAlphaUtils() {
    }

    public static float get() {
        return alpha;
    }

    public static float set(float value) {
        float previous = alpha;
        alpha = value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
        return previous;
    }

    public static void restore(float previous) {
        alpha = previous;
    }

    public static void reset() {
        alpha = 1.0F;
    }
}
