package unlegit.focus.utilities.impl.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

public final class ScaleUtils {

    private ScaleUtils() {
    }

    public static float getScale(Minecraft mc) {
        if (mc.gameSettings.guiScale <= 1) {
            return 1.0F;
        }

        return new ScaledResolution(mc).getScaleFactor() / 2.0F;
    }

    public static void scale(Minecraft mc) {
        float scale = getScale(mc);

        if (scale == 1.0F) {
            return;
        }

        GlStateManager.scale(scale, scale, scale);
    }

    public static void applyScissor(Minecraft mc, float x1, float y1, float x2, float y2) {
        ScaledResolution resolution = new ScaledResolution(mc);
        float scale = getScale(mc) * resolution.getScaleFactor();

        int deviceX = (int) (x1 * scale);
        int deviceY = (int) ((resolution.getScaledHeight() - y2) * scale);
        int deviceWidth = Math.max(0, (int) ((x2 - x1) * scale));
        int deviceHeight = Math.max(0, (int) ((y2 - y1) * scale));

        GL11.glScissor(deviceX, deviceY, deviceWidth, deviceHeight);
    }

    public static int[] getScaledMouseCoordinates(Minecraft mc, int mouseX, int mouseY) {
        float scale = getScale(mc);

        if (scale == 1.0F) {
            return new int[]{mouseX, mouseY};
        }

        return new int[]{(int) (mouseX / scale), (int) (mouseY / scale)};
    }
}