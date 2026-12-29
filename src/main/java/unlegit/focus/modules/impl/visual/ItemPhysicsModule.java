package unlegit.focus.modules.impl.visual;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.core.settings.impl.NumberSetting;

import java.util.Random;

public class ItemPhysicsModule extends Module {

    private static final float SCALE = 0.5F;
    private static final float FLAT_DEPTH = 0.05375F;
    private static final float SPREAD = 0.15F;

    private final Random random = new Random();

    public ItemPhysicsModule() {
        super("Item Physics", "Dropped items lie flat and spin while they fall.", ModuleCategory.VISUAL);
    }

    public static final NumberSetting rotationSpeed = number("Rotation Speed", 1.5, 1.0, 3.0, 0.5);

    public void renderItem(RenderEntityItem renderer, EntityItem item, double x, double y, double z) {
        ItemStack stack = item.getEntityItem();

        if (stack == null || stack.getItem() == null) {
            return;
        }

        random.setSeed(Item.getIdFromItem(stack.getItem()) + stack.getMetadata());

        renderer.bindItemPhysicsTexture(item);
        renderer.getRenderManager().renderEngine.getTexture(TextureMap.locationBlocksTexture).setBlurMipmap(false, false);
        GlStateManager.enableRescaleNormal();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.enableBlend();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glPushMatrix();

        IBakedModel model = mc.getRenderItem().getItemModelMesher().getItemModel(stack);
        boolean gui3d = model.isGui3d();
        int count = stack.stackSize >= 49 ? 5 : stack.stackSize >= 33 ? 4
                : stack.stackSize >= 17 ? 3 : stack.stackSize >= 2 ? 2 : 1;

        GL11.glTranslated(x, y, z);

        if (gui3d) {
            GL11.glScalef(SCALE, SCALE, SCALE);
        }

        GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(item.rotationYaw, 0.0F, 0.0F, 1.0F);
        GL11.glTranslated(0.0, 0.0, gui3d ? -0.08 : -0.04);

        float speed = rotationSpeed.getValue().floatValue();

        if (gui3d) {
            if (!item.onGround) {
                item.rotationPitch += speed;
            }
        } else if (item.worldObj != null) {
            item.rotationPitch = item.onGround ? 0.0F : item.rotationPitch + speed;
        }

        GL11.glRotatef(item.rotationPitch, 1.0F, 0.0F, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        GL11.glPushMatrix();
        model.getItemCameraTransforms().applyTransform(ItemCameraTransforms.TransformType.GROUND);
        renderModel(stack, model);
        GL11.glPopMatrix();

        if (!gui3d) {
            GL11.glTranslated(0.0, 0.0, FLAT_DEPTH);
        }

        for (int i = 1; i < count; i++) {
            GL11.glPushMatrix();

            if (gui3d) {
                GL11.glTranslated((random.nextFloat() * 2.0F - 1.0F) * SPREAD,
                        (random.nextFloat() * 2.0F - 1.0F) * SPREAD,
                        (random.nextFloat() * 2.0F - 1.0F) * SPREAD);
            }

            model.getItemCameraTransforms().applyTransform(ItemCameraTransforms.TransformType.GROUND);
            renderModel(stack, model);
            GL11.glPopMatrix();

            if (!gui3d) {
                GL11.glTranslated(0.0, 0.0, FLAT_DEPTH);
            }
        }

        GL11.glPopMatrix();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableBlend();
        renderer.bindItemPhysicsTexture(item);
        renderer.getRenderManager().renderEngine.getTexture(TextureMap.locationBlocksTexture).restoreLastBlurMipmap();
    }

    private void renderModel(ItemStack stack, IBakedModel model) {
        try {
            mc.getRenderItem().renderItem(stack, model);
        } catch (Throwable throwable) {
            throwable.printStackTrace();
        }
    }
}
