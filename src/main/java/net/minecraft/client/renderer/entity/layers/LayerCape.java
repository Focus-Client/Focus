package net.minecraft.client.renderer.entity.layers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import unlegit.focus.Focus;
import unlegit.focus.modules.impl.visual.CapeModule;

public class LayerCape implements LayerRenderer<AbstractClientPlayer> {
    private final RenderPlayer playerRenderer;
    private final ResourceLocation cape = new ResourceLocation("focus/cape.png");

    public LayerCape(RenderPlayer playerRendererIn) {
        this.playerRenderer = playerRendererIn;
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer entitylivingbaseIn, float p_177141_2_, float p_177141_3_, float partialTicks, float p_177141_5_, float p_177141_6_, float p_177141_7_, float scale) {
        if (!entitylivingbaseIn.hasPlayerInfo() || entitylivingbaseIn.isInvisible() || !entitylivingbaseIn.isWearing(EnumPlayerModelParts.CAPE)) {
            return;
        }

        if (renderClientCape(entitylivingbaseIn, partialTicks)) {
            return;
        }

        if (entitylivingbaseIn.getLocationCape() != null) {
            renderCapeModel(entitylivingbaseIn, entitylivingbaseIn.getLocationCape(), partialTicks);
        }
    }

    private boolean renderClientCape(AbstractClientPlayer entitylivingbaseIn, float partialTicks) {
        CapeModule capeModule = Focus.INSTANCE.getModuleManager().getModule(CapeModule.class);
        if (capeModule == null || !capeModule.isEnabled()) {
            return false;
        }

        String playerName = entitylivingbaseIn.getName();
        if (playerName == null) {
            return false;
        }

        Session session = Minecraft.getMinecraft().getSession();
        boolean isSelf = session != null && playerName.equals(session.getUsername());

        if (!isSelf) {
            return false;
        }

        renderCapeModel(entitylivingbaseIn, cape, partialTicks);
        return true;
    }

    private void renderCapeModel(AbstractClientPlayer entitylivingbaseIn, ResourceLocation texture, float partialTicks) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.playerRenderer.bindTexture(texture);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, 0.0F, 0.125F);

        double d0 = entitylivingbaseIn.prevChasingPosX + (entitylivingbaseIn.chasingPosX - entitylivingbaseIn.prevChasingPosX) * (double) partialTicks
                - (entitylivingbaseIn.prevPosX + (entitylivingbaseIn.posX - entitylivingbaseIn.prevPosX) * (double) partialTicks);
        double d1 = entitylivingbaseIn.prevChasingPosY + (entitylivingbaseIn.chasingPosY - entitylivingbaseIn.prevChasingPosY) * (double) partialTicks
                - (entitylivingbaseIn.prevPosY + (entitylivingbaseIn.posY - entitylivingbaseIn.prevPosY) * (double) partialTicks);
        double d2 = entitylivingbaseIn.prevChasingPosZ + (entitylivingbaseIn.chasingPosZ - entitylivingbaseIn.prevChasingPosZ) * (double) partialTicks
                - (entitylivingbaseIn.prevPosZ + (entitylivingbaseIn.posZ - entitylivingbaseIn.prevPosZ) * (double) partialTicks);

        float prevRenderYawOffset = MathHelper.wrapAngleTo180_float(entitylivingbaseIn.prevRenderYawOffset);
        float f = prevRenderYawOffset + (MathHelper.wrapAngleTo180_float(entitylivingbaseIn.renderYawOffset) - prevRenderYawOffset) * partialTicks;
        double d3 = MathHelper.sin(f * (float) Math.PI / 180.0F);
        double d4 = -MathHelper.cos(f * (float) Math.PI / 180.0F);

        float f1 = MathHelper.clamp_float((float) d1 * 10.0F, -6.0F, 32.0F);
        float f2 = (float) (d0 * d3 + d2 * d4) * 100.0F;
        float f3 = (float) (d0 * d4 - d2 * d3) * 100.0F;

        if (f2 < 0.0F) {
            f2 = 0.0F;
        }
        if (f2 > 165.0F) {
            f2 = 165.0F;
        }
        if (f1 < -5.0F) {
            f1 = -5.0F;
        }

        float f4 = entitylivingbaseIn.prevCameraYaw + (entitylivingbaseIn.cameraYaw - entitylivingbaseIn.prevCameraYaw) * partialTicks;
        f1 += MathHelper.sin((entitylivingbaseIn.prevDistanceWalkedModified + (entitylivingbaseIn.distanceWalkedModified - entitylivingbaseIn.prevDistanceWalkedModified) * partialTicks) * 6.0F) * 32.0F * f4;

        if (entitylivingbaseIn.isSneaking()) {
            f1 += 25.0F;
            GlStateManager.translate(0.0F, 0.142F, -0.0178F);
        }

        GlStateManager.rotate(6.0F + f2 / 2.0F + f1, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(f3 / 2.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(-f3 / 2.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);

        this.playerRenderer.getMainModel().renderCape(0.0625F);
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}