package unlegit.focus.core.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

public final class GuiClip {

    private GuiClip() {
    }

    public static void begin(double left, double top, double right, double bottom) {
        ScaledResolution resolution = new ScaledResolution(Minecraft.getMinecraft());
        int factor = resolution.getScaleFactor();
        int x = (int) Math.floor(left * factor);
        int y = (int) Math.floor((resolution.getScaledHeight() - bottom) * factor);
        int width = Math.max(0, (int) Math.ceil((right - left) * factor));
        int height = Math.max(0, (int) Math.ceil((bottom - top) * factor));

        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x, y, width, height);
    }

    public static void beginLocal(double originX, double originY, double x, double y,
                                  double width, double height, double scale) {
        begin(originX + x * scale, originY + y * scale,
                originX + (x + width) * scale, originY + (y + height) * scale);
    }

    public static void end() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }
}
