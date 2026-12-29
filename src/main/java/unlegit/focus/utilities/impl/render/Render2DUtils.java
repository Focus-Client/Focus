package unlegit.focus.utilities.impl.render;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.Color;

import static org.lwjgl.opengl.GL11.*;

public class Render2DUtils extends Utility {
    public static float delta = 0f;

    public static void drawProgressBar(float progress, float centerX, float centerY, float width, float thickness) {
        float percentage = Math.min(1.0f, Math.max(0.0f, progress));
        float half = width / 2;

        int backgroundColor = Color.BLACK.getRGB();
        int firstColor = ColorUtils.getColors().getFirst().getRGB();
        int secondColor = ColorUtils.getColors().getSecond().getRGB();

        Gui.drawRect(centerX - half - 0.5, centerY - 0.5, centerX + half + 0.5, centerY + thickness + 0.5, backgroundColor);
        Gui.drawGradientRect(centerX - half, centerY, centerX - half + (width * percentage), centerY + thickness, firstColor, secondColor);
    }

    public static void customRotatedObject2D(float x, float y, float width, float height, double rotate) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + width / 2f, y + height / 2f, 0);
        GlStateManager.rotate((float) rotate, 0.0f, 0.0f, 1.0f);
        GlStateManager.translate(-(x + width / 2f), -(y + height / 2f), 0);
    }

    public static void drawGradientRect(double left, double top, double right, double bottom,
                                        boolean sideways,
                                        int startColor, int endColor) {

        float sa = (startColor >> 24 & 255) / 255F * FadeComponent.multiplier();
        float sr = (startColor >> 16 & 255) / 255F;
        float sg = (startColor >> 8 & 255) / 255F;
        float sb = (startColor & 255) / 255F;

        float ea = (endColor >> 24 & 255) / 255F * FadeComponent.multiplier();
        float er = (endColor >> 16 & 255) / 255F;
        float eg = (endColor >> 8 & 255) / 255F;
        float eb = (endColor & 255) / 255F;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        GlStateManager.shadeModel(org.lwjgl.opengl.GL11.GL_SMOOTH);

        glBegin(org.lwjgl.opengl.GL11.GL_QUADS);

        if (sideways) {
            GlStateManager.color(sr, sg, sb, sa);
            glVertex2d(left, top);
            glVertex2d(left, bottom);

            GlStateManager.color(er, eg, eb, ea);
            glVertex2d(right, bottom);
            glVertex2d(right, top);
        } else {
            GlStateManager.color(sr, sg, sb, sa);
            glVertex2d(left, top);
            glVertex2d(right, top);

            GlStateManager.color(er, eg, eb, ea);
            glVertex2d(right, bottom);
            glVertex2d(left, bottom);
        }

        glEnd();

        GlStateManager.shadeModel(org.lwjgl.opengl.GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();

        GlStateManager.color(1, 1, 1, 1);
    }

    public static void drawCenteredGradientRect(double left, double top, double right, double bottom,
                                                int edgeColor, int centerColor) {
        float ea = (edgeColor >> 24 & 255) / 255F * FadeComponent.multiplier();
        float er = (edgeColor >> 16 & 255) / 255F;
        float eg = (edgeColor >> 8 & 255) / 255F;
        float eb = (edgeColor & 255) / 255F;

        float ca = (centerColor >> 24 & 255) / 255F * FadeComponent.multiplier();
        float cr = (centerColor >> 16 & 255) / 255F;
        float cg = (centerColor >> 8 & 255) / 255F;
        float cb = (centerColor & 255) / 255F;

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(org.lwjgl.opengl.GL11.GL_SMOOTH);

        glBegin(org.lwjgl.opengl.GL11.GL_QUADS);

        double midX = left + (right - left) / 2.0;

        GlStateManager.color(er, eg, eb, ea);
        glVertex2d(left, top);
        glVertex2d(left, bottom);

        GlStateManager.color(cr, cg, cb, ca);
        glVertex2d(midX, bottom);
        glVertex2d(midX, top);

        GlStateManager.color(cr, cg, cb, ca);
        glVertex2d(midX, top);
        glVertex2d(midX, bottom);

        GlStateManager.color(er, eg, eb, ea);
        glVertex2d(right, bottom);
        glVertex2d(right, top);

        glEnd();

        GlStateManager.shadeModel(org.lwjgl.opengl.GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
    }

    public static void drawCenteredGradientRectVertical(double left, double top, double right, double bottom,
                                                        int edgeColor, int centerColor) {
        float ea = (edgeColor >> 24 & 255) / 255F * FadeComponent.multiplier();
        float er = (edgeColor >> 16 & 255) / 255F;
        float eg = (edgeColor >> 8 & 255) / 255F;
        float eb = (edgeColor & 255) / 255F;

        float ca = (centerColor >> 24 & 255) / 255F * FadeComponent.multiplier();
        float cr = (centerColor >> 16 & 255) / 255F;
        float cg = (centerColor >> 8 & 255) / 255F;
        float cb = (centerColor & 255) / 255F;

        boolean cullFace = glIsEnabled(GL_CULL_FACE);

        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(org.lwjgl.opengl.GL11.GL_SMOOTH);
        glDisable(GL_CULL_FACE);

        glBegin(GL_QUADS);

        double midY = (top + bottom) / 2.0;
        double halfHeight = Math.max(0.5D, midY - top);

        for (double y = top; y < bottom; y += 1.0D) {
            double nextY = Math.min(y + 1.0D, bottom);
            float t = (float) Math.min(1.0D, Math.abs((y + nextY) / 2.0D - midY) / halfHeight);

            float r = cr + (er - cr) * t;
            float g = cg + (eg - cg) * t;
            float b = cb + (eb - cb) * t;
            float a = ca + (ea - ca) * t;

            GlStateManager.color(r, g, b, a);
            glVertex2d(left, y);
            glVertex2d(left, nextY);
            glVertex2d(right, nextY);
            glVertex2d(right, y);
        }

        glEnd();

        if (cullFace) {
            glEnable(GL_CULL_FACE);
        }

        GlStateManager.shadeModel(org.lwjgl.opengl.GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();

        GlStateManager.color(1, 1, 1, 1);
    }

    public static void drawImage(ResourceLocation resourceLocation, float x, float y, float imgWidth, float imgHeight) {
        drawImage(resourceLocation, x, y, imgWidth, imgHeight, 1.0F);
    }

    public static void drawImage(ResourceLocation resourceLocation, float x, float y, float imgWidth, float imgHeight, float alpha) {
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1.0F, 1.0F, 1.0F, Math.max(0.0F, Math.min(1.0F, alpha * FadeComponent.multiplier())));
        mc.getTextureManager().bindTexture(resourceLocation);
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, imgWidth, imgHeight, imgWidth, imgHeight);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
    }

    public static void drawBorderedRect(float x, float y, float width, float height, final float outlineThickness, int rectColor, int outlineColor, boolean top, boolean right, boolean bottom, boolean left) {
        Gui.drawRect2(x, y, width, height, rectColor);
        glEnable(GL_LINE_SMOOTH);
        GlUtils.color(outlineColor);

        GlUtils.setup2DRendering();

        glLineWidth(outlineThickness);
        float cornerValue = (float) (outlineThickness * .19);

        glBegin(GL_LINES);
        glVertex2d(x, y);
        glVertex2d(x, left ? y + height + cornerValue : y);
        glVertex2d(x + width, y + height + cornerValue);
        glVertex2d(x + width, right ? y - cornerValue : y + height + cornerValue);
        glVertex2d(x, y);
        glVertex2d(top ? x + width : x, y);
        glVertex2d(x, y + height);
        glVertex2d(bottom ? x + width : x, y + height);
        glEnd();

        GlUtils.end2DRendering();

        glDisable(GL_LINE_SMOOTH);
    }
}
