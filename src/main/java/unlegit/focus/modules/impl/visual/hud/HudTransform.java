package unlegit.focus.modules.impl.visual.hud;

import net.minecraft.client.renderer.GlStateManager;

public final class HudTransform {

    private HudTransform() {
    }

    public static void push(double x, double y) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0D);
    }

    public static void push(double x, double y, double scale) {
        push(x, y);
        GlStateManager.scale(scale, scale, 1.0D);
    }

    public static void pushPivot(double pivotX, double pivotY, double scale) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(pivotX, pivotY, 0.0D);
        GlStateManager.scale(scale, scale, 1.0D);
        GlStateManager.translate(-pivotX, -pivotY, 0.0D);
    }

    public static void pop() {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}
