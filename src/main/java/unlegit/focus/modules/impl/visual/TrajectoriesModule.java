package unlegit.focus.modules.impl.visual;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemExpBottle;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class TrajectoriesModule extends Module {

    private static final int MAX_VERTEX_COUNT = 1000;

    public static final NumberSetting width = number("Width", 1.0, 0.5, 5.0, 0.5);
    public static final BoolSetting box = bool("Box", true);

    public TrajectoriesModule() {
        super("Trajectories", "Draws the flight path of throwables and bow shots", ModuleCategory.VISUAL);
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        ItemStack stack = mc.thePlayer.getHeldItem();
        if (stack == null) return;

        Item item = stack.getItem();
        boolean bow = item instanceof ItemBow;
        if (!(bow && mc.thePlayer.getItemInUse() != null) && !(item instanceof ItemSnowball) && !(item instanceof ItemEgg) && !(item instanceof ItemEnderPearl)) return;

        Vec3 eye = new Vec3(
                MathUtils.interpolate(mc.thePlayer.lastTickPosX, mc.thePlayer.posX),
                MathUtils.interpolate(mc.thePlayer.lastTickPosY, mc.thePlayer.posY) + mc.thePlayer.getEyeHeight(),
                MathUtils.interpolate(mc.thePlayer.lastTickPosZ, mc.thePlayer.posZ)
        );

        Vec3 position = new Vec3(eye.xCoord, eye.yCoord, eye.zCoord);

        double yawRad = Math.toRadians(mc.thePlayer.rotationYaw);
        double pitchRad = Math.toRadians(mc.thePlayer.rotationPitch);
        double speed = bow ? 1.0f : 0.4f;

        double vx = -Math.sin(yawRad) * Math.cos(pitchRad) * speed;
        double vy = -Math.sin(pitchRad) * speed;
        double vz = Math.cos(yawRad) * Math.cos(pitchRad) * speed;
        double motion = Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx /= motion;
        vy /= motion;
        vz /= motion;

        double power;
        if (bow) {
            double draw = (72000 - mc.thePlayer.getItemInUseCount()) / 20.0f;
            power = MathHelper.clamp_double(draw * draw + draw * 2.0f, 0.0, 1.0) * 3.0;
        } else {
            power = 1.5;
        }

        vx *= power;
        vy *= power;
        vz *= power;

        double gravity = bow ? 0.05 : (item instanceof ItemPotion ? 0.4 : (item instanceof ItemExpBottle ? 0.1 : 0.03));

        List<Vec3> points = new ArrayList<>();

        for (int i = 0; i < MAX_VERTEX_COUNT; i++) {
            points.add(position);
            position = new Vec3(position.xCoord + vx * 0.1, position.yCoord + vy * 0.1, position.zCoord + vz * 0.1);
            vy -= gravity * 0.1;

            MovingObjectPosition result = mc.theWorld.rayTraceBlocks(eye, position);
            if (result != null) break;
        }

        if (points.isEmpty()) return;

        Color color = ColorUtils.getColor();

        GlStateManager.disableDepth();
        Render3DUtils.drawTrail(points, mc.getRenderManager(), color, width.getValue().floatValue());
        GlStateManager.enableDepth();

        if (!box.getValue()) return;

        double x = position.xCoord - mc.getRenderManager().viewerPosX;
        double y = position.yCoord - mc.getRenderManager().viewerPosY;
        double z = position.zCoord - mc.getRenderManager().viewerPosZ;
        AxisAlignedBB bounds = new AxisAlignedBB(x - 0.25, y - 0.25, z - 0.25, x + 0.25, y + 0.25, z + 0.25);

        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        Color fill = ColorUtils.applyOpacity(color, 100.0f / 255.0f);
        GlStateManager.color(fill.getRed() / 255.0f, fill.getGreen() / 255.0f, fill.getBlue() / 255.0f, fill.getAlpha() / 255.0f);
        Render3DUtils.drawBoundingBox(bounds);
        GlStateManager.color(color.getRed() / 255.0f, color.getGreen() / 255.0f, color.getBlue() / 255.0f, 1.0f);
        Render3DUtils.drawOutlinedBoundingBox(bounds);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
