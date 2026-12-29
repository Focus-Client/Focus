package unlegit.focus.utilities.impl.render;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.*;
import java.util.List;

public class Render3DUtils extends Utility {

    public static void drawBoundingBox(final AxisAlignedBB a) {
        final Tessellator tessellator = Tessellator.getInstance();
        final WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        worldrenderer.begin(7, DefaultVertexFormats.POSITION);
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.endVertex();
        tessellator.draw();
    }

    public static void drawOutlinedBoundingBox(final AxisAlignedBB a) {
        final Tessellator tessellator = Tessellator.getInstance();
        final WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        worldrenderer.begin(3, DefaultVertexFormats.POSITION);
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.minY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.maxZ).endVertex();
        worldrenderer.pos((float) a.maxX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.pos((float) a.minX, (float) a.maxY, (float) a.minZ).endVertex();
        worldrenderer.endVertex();
        tessellator.draw();
    }

    public static void drawTrail(List<Vec3> points, RenderManager camera, Color color, float lineWidth) {
        GL11.glPushMatrix();
        GlStateManager.enableBlend();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glLineWidth(lineWidth);
        GL11.glBegin(GL11.GL_LINE_STRIP);

        float fraction = 0.0F;
        float step = 1.0F / points.size();

        for (Vec3 point : points) {
            float alpha = color.getAlpha() * fraction / 255.0F;
            GlStateManager.color(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, alpha);
            GL11.glVertex3d(point.xCoord - camera.viewerPosX,
                    point.yCoord - camera.viewerPosY, point.zCoord - camera.viewerPosZ);
            fraction += step;
        }

        GL11.glEnd();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.0F);
        GL11.glPopMatrix();
        GlStateManager.resetColor();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void renderPlayerPosition(double x, double y, double z) {
        AxisAlignedBB bb = new AxisAlignedBB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
        GlUtils.start3D();
        GlStateManager.pushMatrix();
        GlStateManager.color(ColorUtils.getColor().getRed() / 255f, ColorUtils.getColor().getGreen() / 255f,
                ColorUtils.getColor().getBlue() / 255f, 80 / 255f);
        drawBoundingBox(bb);
        GlStateManager.popMatrix();
        GlUtils.stop3D();
    }

    public static void drawBlockESP(final BlockPos blockPos, final float red, final float green, final float blue, final float alpha, final float lineAlpha, final float lineWidth) {
        GlStateManager.color(red, green, blue, alpha);
        final float x = (float)(blockPos.getX() - mc.getRenderManager().renderPosX);
        final float y = (float)(blockPos.getY() - mc.getRenderManager().renderPosY);
        final float z = (float)(blockPos.getZ() - mc.getRenderManager().renderPosZ);
        final Block block = mc.theWorld.getBlockState(blockPos).getBlock();
        drawBoundingBox(new AxisAlignedBB(x, y, z, x + block.getBlockBoundsMaxX(), y + block.getBlockBoundsMaxY(), z + block.getBlockBoundsMaxZ()));
        if (lineWidth > 0.0f) {
            GL11.glLineWidth(lineWidth);
            GlStateManager.color(red, green, blue, lineAlpha);
            drawOutlinedBoundingBox(new AxisAlignedBB(x, y, z, x + block.getBlockBoundsMaxX(), y + block.getBlockBoundsMaxY(), z + block.getBlockBoundsMaxZ()));
        }
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void drawLine(double x, double y, double z, double x1, double y1, double z1, final int color, final float width) {
        x = x - mc.getRenderManager().renderPosX;
        x1 = x1 - mc.getRenderManager().renderPosX;
        y = y - mc.getRenderManager().renderPosY;
        y1 = y1 - mc.getRenderManager().renderPosY;
        z = z - mc.getRenderManager().renderPosZ;
        z1 = z1 - mc.getRenderManager().renderPosZ;

        GL11.glPushMatrix();
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBlendFunc(770, 771);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glLineWidth(width);

        GlUtils.color(color);
        GL11.glBegin(2);
        GL11.glVertex3d(x, y, z);
        GL11.glVertex3d(x1, y1, z1);
        GL11.glEnd();

        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glPopMatrix();
        GlUtils.color(Color.WHITE.getRGB());
    }
}
