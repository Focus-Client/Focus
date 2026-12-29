package unlegit.focus.modules.impl.visual;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ColorSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.datatypes.tuples.Pair;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.render.EspUtils;
import unlegit.focus.utilities.impl.render.GlUtils;

import java.awt.*;

public class ChinaHatModule extends Module {

    private static final int SEGMENTS = 180;
    private static final double[] SIN_TABLE = new double[SEGMENTS + 1];
    private static final double[] COS_TABLE = new double[SEGMENTS + 1];
    private static final int[] RIM_COLORS = new int[SEGMENTS + 1];
    private static final int[] FAN_COLORS = new int[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * MathHelper.PI2 / 90.0;
            SIN_TABLE[i] = Math.sin(angle);
            COS_TABLE[i] = Math.cos(angle);
        }
    }

    public static final BoolSetting allPlayers = bool("All players", false);
    public static final ModeSetting<ColorMode> colorMode = mode("Color Mode", ColorMode.SYNC);
    public static final ColorSetting color = color("Color", 0xFFFFFFFF, () -> colorMode.getValue() == ColorMode.CUSTOM);

    public enum ColorMode {
        SYNC("Sync"),
        CUSTOM("Custom");

        public final String name;

        ColorMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public ChinaHatModule() {
        super("China Hat", "Renders a china hat on your player", ModuleCategory.VISUAL);
    }

    @EventLink
    public void onRender3DEvent(Render3DEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        float partialTicks = mc.timer.renderPartialTicks;
        double renderPosX = mc.getRenderManager().renderPosX;
        double renderPosY = mc.getRenderManager().renderPosY;
        double renderPosZ = mc.getRenderManager().renderPosZ;

        boolean customMode = colorMode.getValue() == ColorMode.CUSTOM;
        Color customColor = customMode ? color.getColor() : null;
        Pair<Color, Color> syncColors = customMode ? null : ColorUtils.getColors();
        Color syncFirst = syncColors != null ? syncColors.getFirst() : null;
        Color syncSecond = syncColors != null ? syncColors.getSecond() : null;

        populateColorTables(customMode, customColor, syncFirst, syncSecond);
        int apexColor = getApexColor(customMode, customColor, syncFirst, syncSecond);

        GL11.glShadeModel(GL11.GL_SMOOTH);
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.disableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        GL11.glLineWidth(2.0f);

        boolean checkAll = allPlayers.getValue();
        int thirdPerson = mc.gameSettings.thirdPersonView;
        boolean rotationActive = RotationComponent.isActive();

        for (EntityPlayer player : mc.theWorld.playerEntities) {
            boolean self = player == mc.thePlayer;
            if ((!checkAll && !self)
                    || (self && thirdPerson == 0)
                    || player.isDead
                    || player.isInvisible()
                    || (!self && (!EspUtils.isInView(player) || !mc.thePlayer.canEntityBeSeen(player)))) {
                continue;
            }

            GL11.glPushMatrix();

            double posX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks - renderPosX;
            double posY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks - renderPosY;
            double posZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks - renderPosZ;

            AxisAlignedBB bb = player.getEntityBoundingBox();
            double height = bb.maxY - bb.minY + 0.05;
            double radius = (bb.maxX - bb.minX) * 0.85;

            float prevYaw = player.prevRotationYawHead;
            float currYaw = player.rotationYawHead;
            float yaw = prevYaw + MathHelper.wrapAngleTo180_float(currYaw - prevYaw) * partialTicks;

            float pitch;
            if (self && rotationActive) {
                pitch = MathUtils.interpolate(mc.thePlayer.prevRenderPitchHead, mc.thePlayer.renderPitchHead, partialTicks);
            } else {
                pitch = MathUtils.interpolate(player.prevRotationPitch, player.rotationPitch, partialTicks);
            }

            boolean sneaking = player.isSneaking();
            double rimY = (sneaking ? -0.08 : 0.0) - 0.002;
            double fanBaseY = sneaking ? -0.08 : 0.0;
            double apexY = fanBaseY + 0.3;

            GL11.glTranslated(posX, posY + height, posZ);
            GL11.glRotated(-yaw, 0, 1, 0);
            GL11.glRotated(pitch / 3.0, 1, 0, 0);
            GL11.glTranslated(0, 0, pitch / 270.0);

            GL11.glBegin(GL11.GL_LINE_LOOP);
            int lastColor = Integer.MIN_VALUE;
            for (int i = 0; i <= SEGMENTS; i++) {
                int c = RIM_COLORS[i];
                if (c != lastColor) {
                    GlUtils.color(c);
                    lastColor = c;
                }
                GL11.glVertex3d(-SIN_TABLE[i] * radius, rimY, COS_TABLE[i] * radius);
            }
            GL11.glEnd();

            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            GlUtils.color(apexColor);
            lastColor = apexColor;
            GL11.glVertex3d(0.0, apexY, 0.0);

            for (int i = 0; i <= SEGMENTS; i++) {
                int c = FAN_COLORS[i];
                if (c != lastColor) {
                    GlUtils.color(c);
                    lastColor = c;
                }
                GL11.glVertex3d(-SIN_TABLE[i] * radius, fanBaseY, COS_TABLE[i] * radius);
            }
            if (apexColor != lastColor) {
                GlUtils.color(apexColor);
            }
            GL11.glVertex3d(0.0, apexY, 0.0);
            GL11.glEnd();

            GL11.glPopMatrix();
        }

        GlUtils.resetColor();
        GL11.glLineWidth(1.0f);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GL11.glShadeModel(GL11.GL_FLAT);
    }

    private static void populateColorTables(boolean customMode, Color customColor, Color syncFirst, Color syncSecond) {
        if (customMode) {
            int rgb = customColor.getRGB() & 0x00FFFFFF;
            int rim = (0x80 << 24) | rgb;
            int fan = (0x33 << 24) | rgb;
            for (int i = 0; i <= SEGMENTS; i++) {
                RIM_COLORS[i] = rim;
                FAN_COLORS[i] = fan;
            }
            return;
        }

        for (int i = 0; i <= SEGMENTS; i++) {
            Color base = ColorUtils.interpolateColorsBackAndForth(7, i * 4, syncFirst, syncSecond, false);
            int rgb = base.getRGB() & 0x00FFFFFF;
            RIM_COLORS[i] = (0x80 << 24) | rgb;
            FAN_COLORS[i] = (0x33 << 24) | rgb;
        }
    }

    private static int getApexColor(boolean customMode, Color customColor, Color syncFirst, Color syncSecond) {
        Color base = customMode
                ? customColor
                : ColorUtils.interpolateColorsBackAndForth(7, 4, syncFirst, syncSecond, false);
        return (0xB3 << 24) | (base.getRGB() & 0x00FFFFFF);
    }
}