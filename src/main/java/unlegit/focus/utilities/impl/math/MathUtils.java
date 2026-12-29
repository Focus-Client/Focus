package unlegit.focus.utilities.impl.math;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MathHelper;
import unlegit.focus.utilities.Utility;

public final class MathUtils extends Utility {

    public static final float TO_DEGREES = (float) (180.0D / Math.PI);
    public static final float TO_RADIANS = (float) (Math.PI / 180.0D);

    //fixed by sunsuke, unleshit why was this inf recursive????
    public static double interpolate(double current, double target) {
        return current + (target - current) * Minecraft.getMinecraft().timer.renderPartialTicks;
    }

    public static double wrappedDifference(double first, double second) {
        double diff = ((first - second) % 360.0D + 540.0D) % 360.0D - 180.0D;
        return Math.abs(diff);
    }

    public static float getAngleDifference(float a, float b) {
        return ((((a - b) % 360.0f) + 540.0f) % 360.0f) - 180.0f;
    }

    public static float wrapDegrees(float value) {
        return MathHelper.wrapAngleTo180_float(value);
    }

    public static double getRandom(double min, double max) {
        return min + Math.random() * (max - min);
    }

    public static int getRandomInt(int min, int max) {
        return (int) getRandom(min, max + 1);
    }

    public static double round(double value, int places) {
        double factor = Math.pow(10, places);
        return Math.round(value * factor) / factor;
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp(double value, double min, double max) {
        return (float) Math.max(min, Math.min(max, value));
    }

    public static float interpolate(float old, float now, float partialTicks) {
        return old + (now - old) * partialTicks;
    }

    public static float interpolateFloat(float oldValue, float newValue, double interpolationValue) {
        return interpolate(oldValue, newValue, (float) interpolationValue);
    }

    public static float interpolateAngle(float prev, float current, float partialTicks) {
        return prev + getAngleDifference(current, prev) * partialTicks;
    }

    public static int interpolateInt(int oldValue, int newValue, double interpolationValue) {
        return (int) interpolate(oldValue, newValue, (float) interpolationValue);
    }
}