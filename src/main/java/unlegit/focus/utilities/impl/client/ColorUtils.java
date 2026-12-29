package unlegit.focus.utilities.impl.client;

import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.utilities.impl.datatypes.tuples.Pair;
import unlegit.focus.utilities.impl.math.MathUtils;

import java.awt.*;
import java.util.EnumMap;
import java.util.Map;

public final class ColorUtils {

    private static final Map<HudModule.Theme, Color[]> STATIC_COLORS =
            new EnumMap<>(HudModule.Theme.class);

    private static final Color MAIN_COLOR = new Color(161, 82, 230);
    private static final Color[] MTF_COLORS = {
            new Color(91, 206, 250), new Color(245, 169, 184), new Color(255, 255, 255)
    };
    private static final float FADE_CYCLE_MS = 3000.0F;
    private static final float FADE_INDEX_STEP = 0.035F;
    private static final float SHADE_STEP = 0.075F;
    private static final float SHADE_MAX = 0.6F;
    private static final float GRADIENT_DEPTH = 0.45F;

    private ColorUtils() {
    }

    public static Color getMainColor() {
        return MAIN_COLOR;
    }

    public static Color getColor() {
        HudModule.Theme theme = HudModule.theme().getValue();
        long now = System.currentTimeMillis();

        return switch (theme) {
            case RAINBOW -> Color.getHSBColor((now % 3000) / 3000.0F, 0.55F, 0.9F);
            case ASTOLFO -> astolfoColors(15, 75);
            default -> staticColors(theme)[0];
        };
    }

    public static HudModule.ColorMode getColorMode() {
        return HudModule.colorMode.getValue();
    }

    public static Color getArrayColor(int index) {
        HudModule.Theme theme = HudModule.theme().getValue();

        return switch (HudModule.arrayListColorMode.getValue()) {
            case STATIC -> getColor();
            case MTF -> mtfColor(index);
            case FADE -> fadeColor(theme, index);
        };
    }

    public static Pair<Color, Color> getGradient() {
        HudModule.Theme theme = HudModule.theme().getValue();
        Color accent = getColor();

        if (isDynamic(theme)) {
            return Pair.of(accent.darker(), accent.darker().darker());
        }

        if (theme == HudModule.Theme.SUNSET) {
            return getColors();
        }

        return switch (getColorMode()) {
            case DARKEN -> Pair.of(accent, darken(accent, GRADIENT_DEPTH));
            case LIGHTEN -> Pair.of(accent, lighten(accent, GRADIENT_DEPTH));
        };
    }

    public static Pair<Color, Color> getPanelShades() {
        HudModule.Theme theme = HudModule.theme().getValue();
        Color accent = getColor();

        if (isDynamic(theme)) {
            return Pair.of(accent.darker(), accent.darker().darker());
        }

        if (theme == HudModule.Theme.SUNSET) {
            return getColors();
        }

        return switch (getColorMode()) {
            case DARKEN -> Pair.of(darken(accent, 0.3F), darken(accent, 0.55F));
            case LIGHTEN -> Pair.of(lighten(accent, 0.2F), lighten(accent, 0.45F));
        };
    }

    public static Color getGradientStart() {
        return getGradient().getFirst();
    }

    public static Color getGradientEnd() {
        return getGradient().getSecond();
    }

    public static boolean isDynamic(HudModule.Theme theme) {
        return theme == HudModule.Theme.RAINBOW || theme == HudModule.Theme.ASTOLFO;
    }

    public static boolean isShadeless(HudModule.Theme theme) {
        return isDynamic(theme) || theme == HudModule.Theme.SUNSET;
    }

    public static Color mtfColor(int index) {
        return MTF_COLORS[Math.floorMod(index, MTF_COLORS.length)];
    }

    private static Color fadeColor(HudModule.Theme theme, int index) {
        if (isDynamic(theme)) {
            return dynamicColor(theme, index);
        }

        Pair<Color, Color> colors = getColors();
        Color faded = interpolateColorC(colors.getFirst(), colors.getSecond(), pingPong(phase(index)));

        if (isShadeless(theme)) {
            return faded;
        }

        return switch (getColorMode()) {
            case DARKEN -> darken(faded, shade(index));
            case LIGHTEN -> lighten(faded, shade(index));
        };
    }

    private static Color dynamicColor(HudModule.Theme theme, int index) {
        if (theme == HudModule.Theme.RAINBOW) {
            return Color.getHSBColor((System.currentTimeMillis() % 3000) / 3000.0F + index * FADE_INDEX_STEP, 0.55F, 0.9F);
        }

        return astolfoColors(0, index * 10);
    }

    private static float phase(int index) {
        float speed = HudModule.colorSpeed.getValue().floatValue();
        float spread = HudModule.colorSpread.getValue().floatValue();
        float cycle = FADE_CYCLE_MS / speed;
        float progress = (System.currentTimeMillis() % (long) cycle) / cycle;

        return (progress + index * spread) % 1F;
    }

    private static float pingPong(float phase) {
        return phase < 0.5F ? phase * 2F : (1F - phase) * 2F;
    }

    private static float shade(int index) {
        return Math.min(SHADE_MAX, Math.max(0, index) * SHADE_STEP);
    }

    public static Color darken(Color color, float amount) {
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        float factor = 1.0F - MathUtils.clamp(amount, 0.0F, 1.0F);
        return new Color(Color.HSBtoRGB(hsb[0], hsb[1], MathUtils.clamp(hsb[2] * factor, 0.0F, 1.0F)));
    }

    public static Color lighten(Color color, float amount) {
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        float ratio = MathUtils.clamp(amount, 0.0F, 1.0F);
        float saturation = hsb[1] * (1.0F - ratio * 0.45F);
        float brightness = hsb[2] + (1.0F - hsb[2]) * ratio;
        return new Color(Color.HSBtoRGB(hsb[0], MathUtils.clamp(saturation, 0.0F, 1.0F), MathUtils.clamp(brightness, 0.0F, 1.0F)));
    }

    public static Pair<Color, Color> getColors() {
        HudModule.Theme theme = HudModule.theme().getValue();

        return switch (theme) {
            case RAINBOW, ASTOLFO -> {
                Color dynamic = getColor();
                yield Pair.of(dynamic, dynamic);
            }
            default -> {
                Color[] colors = staticColors(theme);
                yield Pair.of(colors[0], colors[1]);
            }
        };
    }

    public static int getWaveColor(int index) {
        Pair<Color, Color> colors = getColors();
        return interpolateColorsBackAndForth(5, index * 12, colors.getFirst(), colors.getSecond(), false).getRGB();
    }

    public static Color astolfoColors(int yOffset, int yTotal) {
        float speed = 2900.0F;
        float hue = (float) (System.currentTimeMillis() % (int) speed) + (yTotal - yOffset) * 9.0F;

        while (hue > speed) {
            hue -= speed;
        }

        hue /= speed;

        if (hue > 0.5F) {
            hue = 0.5F - (hue - 0.5F);
        }

        hue += 0.5F;
        return new Color(Color.HSBtoRGB(hue, 0.5F, 1.0F));
    }

    public static Color applyOpacity(Color color, float opacity) {
        opacity = Math.min(1, Math.max(0, opacity));
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (color.getAlpha() * opacity));
    }

    public static int applyOpacity(int color, float opacity) {
        return applyOpacity(new Color(color), opacity).getRGB();
    }

    public static Color interpolateColorC(Color color1, Color color2, float amount) {
        amount = Math.min(1, Math.max(0, amount));
        return new Color(
                MathUtils.interpolateInt(color1.getRed(), color2.getRed(), amount),
                MathUtils.interpolateInt(color1.getGreen(), color2.getGreen(), amount),
                MathUtils.interpolateInt(color1.getBlue(), color2.getBlue(), amount),
                MathUtils.interpolateInt(color1.getAlpha(), color2.getAlpha(), amount)
        );
    }

    public static Color interpolateColorHue(Color color1, Color color2, float amount) {
        amount = Math.min(1, Math.max(0, amount));

        float[] color1HSB = Color.RGBtoHSB(color1.getRed(), color1.getGreen(), color1.getBlue(), null);
        float[] color2HSB = Color.RGBtoHSB(color2.getRed(), color2.getGreen(), color2.getBlue(), null);

        Color resultColor = Color.getHSBColor(
                MathUtils.interpolateFloat(color1HSB[0], color2HSB[0], amount),
                MathUtils.interpolateFloat(color1HSB[1], color2HSB[1], amount),
                MathUtils.interpolateFloat(color1HSB[2], color2HSB[2], amount)
        );

        return applyOpacity(resultColor, MathUtils.interpolateInt(color1.getAlpha(), color2.getAlpha(), amount) / 255f);
    }

    public static Color interpolateColorsBackAndForth(int speed, int index, Color start, Color end, boolean trueColor) {
        int clampedSpeed = Math.max(1, Math.min(10, speed));
        double speedMultiplier = clampedSpeed * 0.05;

        int angle = (int) ((System.currentTimeMillis() * speedMultiplier + index) % 360);
        angle = (angle >= 180 ? 360 - angle : angle) * 2;

        return trueColor ? interpolateColorHue(start, end, angle / 360f) : interpolateColorC(start, end, angle / 360f);
    }

    public static int interpolateColor(int from, int to, float fraction) {
        return interpolateColor(new Color(from, true), new Color(to, true), fraction);
    }

    public static int interpolateColor(Color from, Color to, float fraction) {
        fraction = MathUtils.clamp(fraction, 0.0F, 1.0F);
        int red = (int) (from.getRed() + (to.getRed() - from.getRed()) * fraction);
        int green = (int) (from.getGreen() + (to.getGreen() - from.getGreen()) * fraction);
        int blue = (int) (from.getBlue() + (to.getBlue() - from.getBlue()) * fraction);
        int alpha = (int) (from.getAlpha() + (to.getAlpha() - from.getAlpha()) * fraction);
        return new Color(red, green, blue, alpha).getRGB();
    }

    public static int withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha).getRGB();
    }

    private static Color[] customColors() {
        Color first = HudModule.instance().customColor().getColor();
        return new Color[]{first, darken(first, 0.45F)};
    }

    private static Color[] staticColors(HudModule.Theme theme) {
        if (theme == HudModule.Theme.CUSTOM) {
            return customColors();
        }

        Color[] cached = STATIC_COLORS.get(theme);

        if (cached != null) {
            return cached;
        }

        Color first;
        Color second = switch (theme) {
            case RED -> {
                first = new Color(235, 61, 84);
                yield new Color(146, 20, 44);
            }
            case ICE_BLUE -> {
                first = new Color(196, 240, 255);
                yield new Color(46, 118, 172);
            }
            case MONOCHROME -> {
                first = new Color(232, 236, 242);
                yield new Color(92, 98, 110);
            }
            case VIOLET -> {
                first = new Color(186, 178, 255);
                yield new Color(108, 84, 224);
            }
            case SAKURA -> {
                first = new Color(255, 205, 214);
                yield new Color(204, 116, 138);
            }
            case MAGENTA -> {
                first = new Color(255, 92, 190);
                yield new Color(168, 12, 118);
            }
            case EMERALD -> {
                first = new Color(110, 240, 178);
                yield new Color(16, 134, 96);
            }
            case AMBER -> {
                first = new Color(255, 214, 128);
                yield new Color(214, 130, 25);
            }
            case AQUA -> {
                first = new Color(128, 244, 240);
                yield new Color(16, 128, 156);
            }
            case SUNSET -> {
                first = getMainColor();
                yield new Color(154, 60, 5);
            }
            default -> {
                first = getMainColor();
                yield new Color(104, 44, 168);
            }
        };

        cached = new Color[]{first, second};
        STATIC_COLORS.put(theme, cached);
        return cached;
    }
}