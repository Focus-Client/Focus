package unlegit.focus.core.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

public final class GuiScale {

    private static final double[] offsets = new double[8];
    private static final double[] scales = new double[8];
    private static int depth;

    static {
        scales[0] = 1.0D;
    }

    private GuiScale() {
    }

    public static void push(double pivotX, double pivotY, double scale) {
        double applied = scale <= 0.0D ? 1.0D : scale;

        GlStateManager.pushMatrix();
        GlStateManager.translate(pivotX, pivotY, 0.0D);
        GlStateManager.scale(applied, applied, 1.0D);
        GlStateManager.translate(-pivotX, -pivotY, 0.0D);

        depth++;
        offsets[depth] = offsets[depth - 1] + scales[depth - 1] * pivotX * (1.0D - applied);
        scales[depth] = scales[depth - 1] * applied;
    }

    public static void pop() {
        if (depth <= 0) {
            return;
        }

        GlStateManager.popMatrix();
        depth--;
    }

    public static double scale() {
        return scales[depth];
    }

    public static double toScreenX(double x) {
        return offsets[depth] + x * scales[depth];
    }

    public static double toScreenY(double y) {
        return offsets[depth] + y * scales[depth];
    }

    public static double toLocalX(double x, double pivot, double scale) {
        return scale <= 0.0D ? x : pivot + (x - pivot) / scale;
    }

    public static double toLocalY(double y, double pivot, double scale) {
        return scale <= 0.0D ? y : pivot + (y - pivot) / scale;
    }

    public static void scissor(double left, double top, double right, double bottom) {
        ScaledResolution resolution = new ScaledResolution(Minecraft.getMinecraft());
        int factor = resolution.getScaleFactor();
        double screenLeft = toScreenX(left);
        double screenRight = toScreenX(right);
        double screenTop = toScreenY(top);
        double screenBottom = toScreenY(bottom);

        int x = (int) Math.floor(screenLeft * factor);
        int y = (int) Math.floor((resolution.getScaledHeight() - screenBottom) * factor);
        int width = (int) Math.ceil((screenRight - screenLeft) * factor);
        int height = (int) Math.ceil((screenBottom - screenTop) * factor);

        GL11.glScissor(x, y, Math.max(0, width), Math.max(0, height));
    }
}
