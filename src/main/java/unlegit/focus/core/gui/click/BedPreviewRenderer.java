package unlegit.focus.core.gui.click;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import org.lwjgl.opengl.GL11;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.modules.impl.player.beddefense.BedDefenseBlockType;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePlacement;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePreset;

import java.util.List;

public final class BedPreviewRenderer {

    private BedPreviewRenderer() {
    }

    private static final class Transform {
        static final Transform IDENTITY = new Transform(1.0F, 0.0F, 0.0F);
        final float scale;
        final float yOffset;
        final float rotation;

        Transform(float scale, float yOffset, float rotation) {
            this.scale = scale;
            this.yOffset = yOffset;
            this.rotation = rotation;
        }
    }

    public static Block blockFor(BedDefenseBlockType type, int blockId) {
        switch (type) {
            case WOOL:
                return Blocks.wool;
            case GLASS:
                return Blocks.glass;
            case WOOD:
                return Blocks.planks;
            case END_STONE:
                return Blocks.end_stone;
            case CLAY:
                return Blocks.hardened_clay;
            case OBSIDIAN:
                return Blocks.obsidian;
            default:
                Block found = Block.getBlockById(blockId);
                return found != null ? found : Blocks.barrier;
        }
    }

    private static void renderBlock(BlockRendererDispatcher dispatcher, IBlockState state, Transform transform,
                                    float x, float y, float z) {
        if (state.getBlock().getRenderType() == -1) {
            return;
        }
        GL11.glPushMatrix();
        GL11.glTranslatef(x + 0.5F, (y + 0.5F) + transform.yOffset, z + 0.5F);
        GL11.glRotatef(transform.rotation, 0.35F, 1.0F, 0.2F);
        GL11.glScalef(transform.scale, transform.scale, transform.scale);
        GL11.glTranslatef(-0.5F, -0.5F, -0.5F);
        GL11.glRotatef(-90.0F, 0.0F, 1.0F, 0.0F);
        int renderType = state.getBlock().getRenderType();
        if (renderType == 2) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F);
            Item item = Item.getItemFromBlock(state.getBlock());
            TileEntityItemStackRenderer.instance.renderByItem(new ItemStack(item));
        } else if (renderType == 3) {
            IBakedModel model = dispatcher.getBlockModelShapes().getModelForState(state);
            dispatcher.getBlockModelRenderer().renderModelBrightness(model, state, 1.0F, true);
        }
        GL11.glPopMatrix();
    }

    public static void render(BedDefensePreset preset, long time, float rotation,
                              double x, double y, double w, double h) {
        BedDefenseBounds bounds = BedDefenseBounds.of(preset);
        float scale = bounds.fitScale((float) w - 8.0F, (float) h - 8.0F);
        Minecraft mc = Minecraft.getMinecraft();
        BlockRendererDispatcher dispatcher = mc.getBlockRendererDispatcher();
        GuiDraw.pushClip(x, y, x + w, y + h);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableCull();
        RenderHelper.enableStandardItemLighting();
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        GL11.glTranslatef((float) (x + w / 2.0D), (float) (y + h / 2.0D + 1.0D), 150.0F);
        GL11.glScalef(scale, -scale, scale);
        GL11.glRotatef(28.0F, 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(rotation, 0.0F, 1.0F, 0.0F);
        GL11.glTranslatef(-((bounds.maxX + bounds.minX) / 2.0F), -((bounds.maxY + bounds.minY) / 2.0F),
                -((bounds.maxZ + bounds.minZ) / 2.0F));
        IBlockState foot = Blocks.bed.getDefaultState()
                .withProperty(BlockBed.FACING, EnumFacing.SOUTH)
                .withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT)
                .withProperty(BlockBed.OCCUPIED, Boolean.FALSE);
        IBlockState head = foot.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD);
        renderBlock(dispatcher, foot, Transform.IDENTITY, 0.0F, 0.0F, 0.0F);
        renderBlock(dispatcher, head, Transform.IDENTITY, 0.0F, 0.0F, 1.0F);
        List<BedDefensePlacement> placements = preset.placements;
        int n = placements.size();
        if (n != 0) {
            int tIn = (int) Math.max(650L, Math.min(3200L, 120L * n));
            int tOut = (int) Math.max(400L, Math.min(1600L, 55L * n));
            long t = time % (tIn + tOut + 2100);
            for (int i = 0; i < n; i++) {
                Transform transform;
                if (tIn > t) {
                    float p = (float) (t * n) / (float) tIn - (float) i;
                    if (p <= 0.0F) {
                        transform = null;
                    } else if (p >= 1.0F) {
                        transform = Transform.IDENTITY;
                    } else {
                        float s = (float) Math.sin(p * Math.PI) * 0.12F;
                        transform = new Transform(1.0F - (1.0F - p) * (1.0F - p) * (1.0F - p) + s, 0.0F, 0.0F);
                    }
                } else if (t - tIn < 1800L) {
                    transform = Transform.IDENTITY;
                } else if (tOut > t - tIn - 1800L) {
                    float q = (float) ((t - tIn - 1800L) * n) / (float) tOut - (float) (n - 1 - i);
                    if (q >= 1.0F) {
                        transform = null;
                    } else if (q <= 0.0F) {
                        transform = Transform.IDENTITY;
                    } else {
                        float sign = (i & 1) != 0 ? -1.0F : 1.0F;
                        transform = new Transform(1.0F - q * q, q * 0.35F, sign * (q * 35.0F));
                    }
                } else {
                    transform = null;
                }
                if (transform != null && 0.0F < transform.scale) {
                    BedDefensePlacement placement = placements.get(i);
                    Block block = blockFor(placement.type, placement.blockId);
                    renderBlock(dispatcher, block.getDefaultState(), transform, placement.x, placement.y, placement.z);
                }
            }
        }
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableCull();
        GlStateManager.disableRescaleNormal();
        GL11.glPopMatrix();
        GL11.glPopAttrib();
        GuiDraw.popClip();
        GlStateManager.disableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
