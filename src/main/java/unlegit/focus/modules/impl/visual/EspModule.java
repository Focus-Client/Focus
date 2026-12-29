package unlegit.focus.modules.impl.visual;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.render.PlayerModelEvent;
import unlegit.focus.core.events.impl.render.Render2DEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.rendering.lwjgl.GLU;
import unlegit.focus.core.settings.impl.*;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.AntiBotModule;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.player.HealthTrackerUtils;
import unlegit.focus.utilities.impl.render.EspUtils;

import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EspModule extends Module {

    private static final float LINE_WIDTH = 0.5F;
    private static final float OUTLINE_EXTRA = 0.5F;
    private static final double PADDING = 2.0;
    private static final double NAMETAG_GAP = 2.0;
    private static final double BAR_WIDTH = 0.5F;
    private static final double BAR_OUTLINE = 0.5;
    private static final double BAR_GAP = 3.0;
    private static final float BAR_BG_ALPHA = 0.5F;
    private static final double ARMOR_BAR_HEIGHT = 1.5;

    private static final int COLOR_BLACK = 0xFF000000;
    private static final int COLOR_DARK_GRAY = 0xFF404040;
    private static final int COLOR_RED = 0xFFFF0000;
    private static final int COLOR_ORANGE = 0xFFFFC800;
    private static final int COLOR_YELLOW = 0xFFFFFF00;
    private static final int COLOR_GREEN = 0xFF00FF00;

    private static final float RAD_TO_DEG = 57.295776F;
    private static final int PRUNE_INTERVAL = 200;
    private static final int HEAD = 0;
    private static final int RIGHT_ARM = 3;
    private static final int LEFT_ARM = 6;
    private static final int RIGHT_LEG = 9;
    private static final int LEFT_LEG = 12;

    private static final String HEART = "\u2764";
    private static final String HACKER_TAG = "[HACKER]";
    private static final int BADGE_PADDING = 3;
    private static final int BADGE_GAP = 4;
    private static final int GAP = 3;
    private static final int BG_COLOR = new Color(0, 0, 0, 100).getRGB();
    private static final int COLOR_WHITE = 0xFFFFFFFF;
    private static final float ITEM_BG_ALPHA = 0.5F;
    private static final float ITEM_SCALE = 0.55F;
    private static final int ITEM_SIZE = 9;
    private static final int ITEM_SPACING = 1;
    private static final int ITEM_MARGIN = 3;
    private static final String[] HEALTH_CACHE = new String[2049];

    private ScaledResolution resolution;
    private int resWidth = -1;
    private int resHeight = -1;
    private int resScale = -1;
    private int screenWidth;
    private int screenHeight;
    private int scaleFactor;

    private final double[] bounds = new double[4];
    private final double[] projected = new double[2];
    private final ItemStack[] stackBuffer = new ItemStack[5];

    private final Map<EntityPlayer, float[]> skeletonAngles = new HashMap<>();
    private World skeletonWorld;
    private int pruneTicks;

    private float tagScale = 1.0F;
    private int heartWidth;

    public static final SectionSetting espSection = section("ESP");
    public static final ModeSetting<Mode> mode = espSection.mode("Mode", Mode.CORNERS);
    public static final BoolSetting customColorToggle = espSection.bool("Custom Color", false);
    public static final ColorSetting customColor = espSection.color("Custom Color", Color.WHITE.darker().getRGB(),
            () -> customColorToggle.getValue());
    public static final BoolSetting healthBars = espSection.bool("Health Bars", true);
    public static final BoolSetting armorBar = espSection.bool("Armor Bar", true);
    public static final BoolSetting renderSelf = espSection.bool("Render Self", true);
    public static final BoolSetting skeletons = espSection.bool("Skeletons", false);
    public static final NumberSetting skeletonWidth = espSection.number("Skeleton Width", 1.0, 0.5, 5.0, 0.1,
            skeletons::getValue);

    public static final SectionSetting nametagsSection = section("Nametags");
    public static final BoolSetting nametags = nametagsSection.bool("Nametags", true);
    public static final BoolSetting items = nametagsSection.bool("Items", true);
    public static final BoolSetting heldItem = nametagsSection.bool("Held Item", true);
    public static final NumberSetting scale = nametagsSection.number("Scale", 0.7, 0.5, 3.0, 0.1);

    public static final SectionSetting chamsSection = section("Chams");
    public static final BoolSetting chams = chamsSection.bool("Chams", false);
    public static final BoolSetting chamsTileEntities = chamsSection.bool("Chests", false);

    public EspModule() {
        super("ESP", "Draws boxes, nametags and chams", ModuleCategory.VISUAL);
    }

    public enum Mode {
        BOX("Box"),
        CORNERS("Corners");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public boolean shouldRenderChams(Entity entity) {
        if (!isEnabled() || !chams.getValue() || !(entity instanceof EntityPlayer)) {
            return false;
        }

        if (entity == mc.thePlayer && mc.gameSettings.thirdPersonView == 0) {
            return false;
        }

        return mc.thePlayer != null && !mc.thePlayer.canEntityBeSeen(entity);
    }

    public boolean doRenderChamsTileEntities() {
        return isEnabled() && chams.getValue() && chamsTileEntities.getValue();
    }

    private static boolean isNpc(EntityPlayer player) {
        return player.getName().contains("[NPC]") || AntiBotModule.isBot(player);
    }

    public boolean computeBounds(EntityPlayer player, float partialTicks, double viewerX, double viewerY, double viewerZ, int guiScaleFactor, int guiWidth, int guiHeight, double[] out) {
        AxisAlignedBB bb = player.getEntityBoundingBox();
        double boxHeight = bb.maxY - bb.minY;
        if (boxHeight <= 0.0) {
            return false;
        }

        double cx = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks - viewerX;
        double cy = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks - viewerY;
        double cz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks - viewerZ;

        if (!projectPoint(cx, cy + (bb.minY - player.posY), cz, guiScaleFactor, guiHeight)) {
            return false;
        }
        double bottomScreenX = projected[0];
        double bottomScreenY = projected[1];

        if (!projectPoint(cx, cy + (bb.maxY - player.posY), cz, guiScaleFactor, guiHeight)) {
            return false;
        }
        double topScreenX = projected[0];
        double topScreenY = projected[1];

        double topY = Math.min(topScreenY, bottomScreenY);
        double bottomY = Math.max(topScreenY, bottomScreenY);
        double centerX = (topScreenX + bottomScreenX) / 2.0;
        double halfWidth = (bottomY - topY) * (player.width / boxHeight) / 2.0;

        out[0] = centerX - halfWidth - PADDING;
        out[1] = topY - 4;
        out[2] = centerX + halfWidth + PADDING;
        out[3] = bottomY + 4;

        return !(out[2] < 0 || out[0] > guiWidth || out[3] < 0 || out[1] > guiHeight);
    }

    private boolean projectPoint(double x, double y, double z, int guiScaleFactor, int guiHeight) {
        EspUtils.windPos.clear();
        if (!GLU.gluProject((float) x, (float) y, (float) z,
                ActiveRenderInfo.MODELVIEW,
                ActiveRenderInfo.PROJECTION,
                ActiveRenderInfo.VIEWPORT,
                EspUtils.windPos)) {
            return false;
        }

        if (EspUtils.windPos.get(2) > 1) {
            return false;
        }

        projected[0] = EspUtils.windPos.get(0) / guiScaleFactor;
        projected[1] = guiHeight - EspUtils.windPos.get(1) / guiScaleFactor;
        return true;
    }

    public double getHeldItemOffset(EntityPlayer player) {
        return isEnabled() && armorBar.getValue() && player.getTotalArmorValue() > 0 ? BAR_GAP + ARMOR_BAR_HEIGHT + 3.0 : 4.0;
    }

    @EventLink(value = EventPriority.HIGH)
    public void onPlayerModel(PlayerModelEvent event) {
        captureAngles(event.getPlayer(), event.getModel());
    }

    private void captureAngles(Entity entity, ModelPlayer model) {
        if (!skeletons.getValue() || model == null || !(entity instanceof EntityPlayer)) {
            return;
        }

        EntityPlayer player = (EntityPlayer) entity;
        if (isNpc(player)) {
            return;
        }

        float[] a = skeletonAngles.get(player);
        if (a == null) {
            a = new float[15];
            skeletonAngles.put(player, a);
        }

        a[HEAD] = model.bipedHead.rotateAngleX;
        a[HEAD + 1] = model.bipedHead.rotateAngleY;
        a[HEAD + 2] = model.bipedHead.rotateAngleZ;
        a[RIGHT_ARM] = model.bipedRightArm.rotateAngleX;
        a[RIGHT_ARM + 1] = model.bipedRightArm.rotateAngleY;
        a[RIGHT_ARM + 2] = model.bipedRightArm.rotateAngleZ;
        a[LEFT_ARM] = model.bipedLeftArm.rotateAngleX;
        a[LEFT_ARM + 1] = model.bipedLeftArm.rotateAngleY;
        a[LEFT_ARM + 2] = model.bipedLeftArm.rotateAngleZ;
        a[RIGHT_LEG] = model.bipedRightLeg.rotateAngleX;
        a[RIGHT_LEG + 1] = model.bipedRightLeg.rotateAngleY;
        a[RIGHT_LEG + 2] = model.bipedRightLeg.rotateAngleZ;
        a[LEFT_LEG] = model.bipedLeftLeg.rotateAngleX;
        a[LEFT_LEG + 1] = model.bipedLeftLeg.rotateAngleY;
        a[LEFT_LEG + 2] = model.bipedLeftLeg.rotateAngleZ;
    }

    @EventLink(value = EventPriority.HIGH)
    public void onRender3D(Render3DEvent event) {
        if (!skeletons.getValue() || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }

        if (mc.theWorld != skeletonWorld) {
            skeletonAngles.clear();
            skeletonWorld = mc.theWorld;
        }

        if (++pruneTicks >= PRUNE_INTERVAL) {
            pruneTicks = 0;
            skeletonAngles.keySet().removeIf(e -> e.isDead);
        }

        List<EntityPlayer> players = mc.theWorld.playerEntities;
        int size = players.size();
        if (size == 0) {
            return;
        }

        float partialTicks = mc.timer.renderPartialTicks;
        RenderManager renderManager = mc.getRenderManager();
        double renderX = renderManager.renderPosX;
        double renderY = renderManager.renderPosY;
        double renderZ = renderManager.renderPosZ;
        boolean selfVisible = mc.gameSettings.thirdPersonView != 0 && renderSelf.getValue();

        int rgb = customColorToggle.getValue() ? customColor.getColor().getRGB() : ColorUtils.getColor().getRGB();

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        GL11.glLineWidth(((Number) skeletonWidth.getValue()).floatValue());
        setColor(rgb | COLOR_BLACK);

        try {
            for (int i = 0; i < size; i++) {
                EntityPlayer player = players.get(i);
                if (player.isInvisible() || !player.isEntityAlive() || player.isPlayerSleeping() || isNpc(player)) {
                    continue;
                }
                if (player == mc.thePlayer && !selfVisible) {
                    continue;
                }

                float[] angles = skeletonAngles.get(player);
                if (angles == null) {
                    continue;
                }

                drawSkeleton(player, angles, partialTicks, renderX, renderY, renderZ);
            }
        } finally {
            GL11.glLineWidth(1.0F);
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            restoreColor();
        }
    }

    private void drawSkeleton(EntityPlayer entity, float[] a, float partialTicks, double renderX, double renderY, double renderZ) {
        boolean sneaking = entity.isSneaking();
        double interpX = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks;
        double interpY = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks;
        double interpZ = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks;
        float yawOffset = entity.prevRenderYawOffset + (entity.renderYawOffset - entity.prevRenderYawOffset) * partialTicks;
        double legHeight = sneaking ? 0.6 : 0.75;
        double shoulderY = legHeight + 0.55;

        GL11.glPushMatrix();
        GL11.glTranslated(interpX - renderX, interpY - renderY, interpZ - renderZ);
        GL11.glRotatef(-yawOffset, 0.0F, 1.0F, 0.0F);
        if (sneaking) {
            GL11.glTranslated(0.0, 0.0, -0.235);
        }

        drawLimb(-0.125, legHeight, a, RIGHT_LEG, legHeight);
        drawLimb(0.125, legHeight, a, LEFT_LEG, legHeight);

        if (sneaking) {
            GL11.glTranslated(0.0, 0.0, 0.25);
        }

        GL11.glPushMatrix();
        if (sneaking) {
            GL11.glTranslated(0.0, -0.05, -0.01725);
        }

        drawLimb(-0.375, shoulderY, a, RIGHT_ARM, 0.5);
        drawLimb(0.375, shoulderY, a, LEFT_ARM, 0.5);

        GL11.glRotatef(yawOffset - entity.rotationYawHead, 0.0F, 1.0F, 0.0F);
        GL11.glPushMatrix();
        GL11.glTranslated(0.0, shoulderY, 0.0);
        if (a[HEAD] != 0.0F) {
            GL11.glRotatef(a[HEAD] * RAD_TO_DEG, 1.0F, 0.0F, 0.0F);
        }
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(0.0, 0.0, 0.0);
        GL11.glVertex3d(0.0, 0.3, 0.0);
        GL11.glEnd();
        GL11.glPopMatrix();
        GL11.glPopMatrix();

        if (sneaking) {
            GL11.glRotatef(25.0F, 1.0F, 0.0F, 0.0F);
            GL11.glTranslated(0.0, -0.16175, -0.48025);
        }

        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(-0.125, legHeight, 0.0);
        GL11.glVertex3d(0.125, legHeight, 0.0);
        GL11.glVertex3d(0.0, legHeight, 0.0);
        GL11.glVertex3d(0.0, shoulderY, 0.0);
        GL11.glVertex3d(-0.375, shoulderY, 0.0);
        GL11.glVertex3d(0.375, shoulderY, 0.0);
        GL11.glEnd();

        GL11.glPopMatrix();
    }

    private static void drawLimb(double x, double y, float[] a, int offset, double length) {
        GL11.glPushMatrix();
        GL11.glTranslated(x, y, 0.0);
        if (a[offset] != 0.0F) {
            GL11.glRotatef(a[offset] * RAD_TO_DEG, 1.0F, 0.0F, 0.0F);
        }
        if (a[offset + 1] != 0.0F) {
            GL11.glRotatef(a[offset + 1] * RAD_TO_DEG, 0.0F, 1.0F, 0.0F);
        }
        if (a[offset + 2] != 0.0F) {
            GL11.glRotatef(a[offset + 2] * RAD_TO_DEG, 0.0F, 0.0F, 1.0F);
        }
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(0.0, 0.0, 0.0);
        GL11.glVertex3d(0.0, -length, 0.0);
        GL11.glEnd();
        GL11.glPopMatrix();
    }

    @EventLink
    public void onRender2D(Render2DEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }

        List<EntityPlayer> players = mc.theWorld.playerEntities;
        int size = players.size();
        if (size == 0) {
            return;
        }

        if (resolution == null || resWidth != mc.displayWidth || resHeight != mc.displayHeight || resScale != mc.gameSettings.guiScale) {
            resolution = new ScaledResolution(mc);
            resWidth = mc.displayWidth;
            resHeight = mc.displayHeight;
            resScale = mc.gameSettings.guiScale;
        }

        screenWidth = resolution.getScaledWidth();
        screenHeight = resolution.getScaledHeight();
        scaleFactor = resolution.getScaleFactor();

        float partialTicks = mc.timer.renderPartialTicks;
        double viewerX = mc.getRenderManager().viewerPosX;
        double viewerY = mc.getRenderManager().viewerPosY;
        double viewerZ = mc.getRenderManager().viewerPosZ;

        int themeColor = ColorUtils.getColor().getRGB();
        int espColor = customColorToggle.getValue() ? customColor.getColor().getRGB() : themeColor;
        boolean selfVisible = mc.gameSettings.thirdPersonView != 0 && renderSelf.getValue();

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();

        try {
            for (int i = 0; i < size; i++) {
                EntityPlayer player = players.get(i);
                if (player == mc.thePlayer && !selfVisible) {
                    continue;
                }
                if (isNpc(player)) {
                    continue;
                }

                if (!computeBounds(player, partialTicks, viewerX, viewerY, viewerZ, scaleFactor, screenWidth, screenHeight, bounds)) {
                    continue;
                }

                render2DESP(player, espColor, themeColor);
            }
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.enableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            restoreColor();
        }

        if (nametags.getValue()) {
            renderNametags(players, partialTicks, viewerX, viewerY, viewerZ, selfVisible);
        }
    }

    private void renderNametags(List<EntityPlayer> players, float partialTicks, double viewerX, double viewerY,
                                double viewerZ, boolean selfVisible) {
        tagScale = ((Number) scale.getValue()).floatValue();
        heartWidth = mc.fontRendererObj.getStringWidth(HEART);

        int size = players.size();

        try {
            for (int i = 0; i < size; i++) {
                EntityPlayer player = players.get(i);
                if (player == mc.thePlayer && !selfVisible) {
                    continue;
                }
                if (isNpc(player)) {
                    continue;
                }

                if (!computeBounds(player, partialTicks, viewerX, viewerY, viewerZ, scaleFactor, screenWidth, screenHeight, bounds)) {
                    continue;
                }

                renderNameTag(player, player == mc.thePlayer && selfVisible);

                if (heldItem.getValue()) {
                    renderHeldItem(player);
                }
            }
        } finally {
            restoreColor();
        }
    }

    private void renderNameTag(EntityPlayer player, boolean isSelf) {
        double anchorX = (bounds[0] + bounds[2]) / 2.0;
        double anchorY = bounds[1] - NAMETAG_GAP;

        String name = player.getName();
        String healthText = healthString(HealthTrackerUtils.getHealth(player));

        int fontHeight = getFontHeight();
        int nameWidth = getStringWidth(name);
        int healthWidth = getStringWidth(healthText);
        int hackerWidth = HackerDetectorModule.isFlagged(player) ? getStringWidth(HACKER_TAG) + GAP : 0;



        int mainTextWidth = nameWidth + hackerWidth + GAP + healthWidth + GAP + heartWidth;
        int totalWidth = mainTextWidth;
        int startX = -(totalWidth / 2);
        int topY = -fontHeight - 1;

        GlStateManager.pushMatrix();
        GlStateManager.translate(snap(anchorX), snap(anchorY), 0.0);
        GlStateManager.scale(tagScale, tagScale, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableCull();
        GlStateManager.disableTexture2D();

        try {
            Gui.drawRect(startX - 4, topY - 2, startX + mainTextWidth + 2, topY + fontHeight + 1, BG_COLOR);
            restoreColor();

            GlStateManager.enableTexture2D();

            int cursorX = startX;
            drawString(name, cursorX, topY, COLOR_WHITE);
            cursorX += nameWidth + GAP;

            if (hackerWidth > 0) {
                drawString(HACKER_TAG, cursorX, topY, COLOR_RED);
                cursorX += hackerWidth;
            }

            drawString(healthText, cursorX, topY, COLOR_WHITE);
            cursorX += healthWidth + GAP;

            mc.fontRendererObj.drawStringWithShadow(HEART, cursorX, topY, COLOR_RED);
            restoreColor();



            if (items.getValue()) {
                drawItems(player, 0.0, topY - 1 - ITEM_MARGIN - ITEM_SIZE);
            }
        } finally {
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            restoreColor();
        }
    }

    private void renderHeldItem(EntityPlayer player) {
        ItemStack held = player.getHeldItem();
        if (held == null) {
            return;
        }

        double centerX = (bounds[0] + bounds[2]) / 2.0;
        double itemY = bounds[3] + getHeldItemOffset(player);

        String itemName = held.getDisplayName();
        int itemWidth = getStringWidth(itemName);
        int itemX = -(itemWidth / 2);

        GlStateManager.pushMatrix();
        GlStateManager.translate(snap(centerX), snap(itemY), 0.0);
        GlStateManager.scale(tagScale, tagScale, 1.0F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableCull();
        GlStateManager.disableTexture2D();

        try {
            setColor(COLOR_BLACK, ITEM_BG_ALPHA);
            quad(itemX - 2, -1, itemX + itemWidth + 2, 9);

            GlStateManager.enableTexture2D();
            drawString(itemName, itemX, 0, COLOR_WHITE);
        } finally {
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
            restoreColor();
        }
    }

    private void drawItems(EntityPlayer player, double centerX, double y) {
        ItemStack[] buffer = stackBuffer;
        int count = 0;

        ItemStack held = player.getHeldItem();
        if (held != null) {
            buffer[count++] = held;
        }
        for (int i = 3; i >= 0; i--) {
            ItemStack armor = player.inventory.armorInventory[i];
            if (armor != null) {
                buffer[count++] = armor;
            }
        }

        if (count == 0) {
            return;
        }

        double totalWidth = count * ITEM_SIZE + (count - 1) * ITEM_SPACING;
        double itemX = centerX - totalWidth / 2.0;

        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        restoreColor();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();

        try {
            for (int i = 0; i < count; i++) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(itemX, y, 0.0);
                GlStateManager.scale(ITEM_SCALE, ITEM_SCALE, 1.0F);
                mc.getRenderItem().renderItemIntoGUI(buffer[i], 0, 0);
                GlStateManager.popMatrix();
                itemX += ITEM_SIZE + ITEM_SPACING;
            }
        } finally {
            for (int i = 0; i < count; i++) {
                buffer[i] = null;
            }
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();

            if (depthTest) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }

            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            restoreColor();
        }
    }

    private void drawBadge(String text, int x, int y, int fontHeight, int width) {
        int theme = ColorUtils.getColor().getRGB();

        GlStateManager.disableTexture2D();
        Gui.drawRect(x, y - 2, x + width, y + fontHeight + 1, BG_COLOR);
        restoreColor();

        GlStateManager.enableTexture2D();
        drawString(text, x + BADGE_PADDING, y, theme);
    }

    private double snap(double value) {
        return Math.round(value * scaleFactor) / (double) scaleFactor;
    }

    private static String healthString(float health) {
        int value = (int) Math.rint(health);
        if (value < 0 || value >= HEALTH_CACHE.length) {
            return Integer.toString(value);
        }
        String cached = HEALTH_CACHE[value];
        if (cached == null) {
            cached = Integer.toString(value);
            HEALTH_CACHE[value] = cached;
        }
        return cached;
    }

    private void render2DESP(EntityPlayer player, int espColor, int themeColor) {
        double drawMinX = bounds[0];
        double drawMinY = bounds[1];
        double drawMaxX = bounds[2];
        double drawMaxY = bounds[3];

        boolean corners = mode.getValue() == Mode.CORNERS;

        if (corners) {
            drawCorners(drawMinX, drawMinY, drawMaxX, drawMaxY, COLOR_BLACK, LINE_WIDTH + OUTLINE_EXTRA);
        } else {
            drawBox(drawMinX, drawMinY, drawMaxX, drawMaxY, COLOR_BLACK, LINE_WIDTH + OUTLINE_EXTRA);
        }

        if (corners) {
            drawCorners(drawMinX, drawMinY, drawMaxX, drawMaxY, espColor, LINE_WIDTH);
        } else {
            drawBox(drawMinX, drawMinY, drawMaxX, drawMaxY, espColor, LINE_WIDTH);
        }

        if (healthBars.getValue()) {
            drawHealthBar(player, drawMinX, drawMaxX, drawMinY, drawMaxY);
        }

        if (armorBar.getValue() && player.getTotalArmorValue() > 0) {
            drawArmorBar(player, drawMinX, drawMaxX, drawMaxY, themeColor);
        }
    }

    private void drawHealthBar(EntityPlayer entity, double minX, double maxX, double topY, double bottomY) {
        double ratio = MathHelper.clamp_double(HealthTrackerUtils.getHealth(entity) / Math.max(1.0F, HealthTrackerUtils.getMaxHealth(entity)), 0.0, 1.0);
        int barColor = ratio < 0.3D ? COLOR_RED : (ratio < 0.5D ? COLOR_ORANGE : (ratio < 0.7D ? COLOR_YELLOW : COLOR_GREEN));

        double barX = minX - BAR_WIDTH - BAR_GAP;
        double filledTop = bottomY - (bottomY - topY) * ratio;

        setColor(COLOR_BLACK);
        quad(barX - BAR_OUTLINE, topY - BAR_OUTLINE, barX + BAR_WIDTH + BAR_OUTLINE, bottomY + BAR_OUTLINE);

        setColor(COLOR_DARK_GRAY, BAR_BG_ALPHA);
        quad(barX, topY, barX + BAR_WIDTH, bottomY);

        setColor(barColor);
        quad(barX, filledTop, barX + BAR_WIDTH, bottomY);
    }

    private void drawArmorBar(EntityPlayer entity, double minX, double maxX, double bottomY, int themeColor) {
        double ratio = MathHelper.clamp_double(entity.getTotalArmorValue() / 20.0, 0.0, 1.0);
        double barY = bottomY + BAR_GAP;
        double filledRight = minX + (maxX - minX) * ratio;

        setColor(COLOR_BLACK);
        quad(minX - BAR_OUTLINE, barY - BAR_OUTLINE, maxX + BAR_OUTLINE, barY + ARMOR_BAR_HEIGHT + BAR_OUTLINE);

        setColor(COLOR_DARK_GRAY, BAR_BG_ALPHA);
        quad(minX, barY, maxX, barY + ARMOR_BAR_HEIGHT);

        setColor(themeColor | COLOR_BLACK);
        quad(minX, barY, filledRight, barY + ARMOR_BAR_HEIGHT);
    }

    private void drawBox(double minX, double minY, double maxX, double maxY, int color, float lineWidth) {
        setColor(color);
        GL11.glLineWidth(lineWidth);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        GL11.glVertex2d(minX, minY);
        GL11.glVertex2d(minX, maxY);
        GL11.glVertex2d(maxX, maxY);
        GL11.glVertex2d(maxX, minY);
        GL11.glEnd();
    }

    private void drawCorners(double minX, double minY, double maxX, double maxY, int color, float lineWidth) {
        double length = Math.min(maxX - minX, maxY - minY) * 0.3;

        setColor(color);
        GL11.glLineWidth(lineWidth);
        GL11.glBegin(GL11.GL_LINES);

        GL11.glVertex2d(minX, minY);
        GL11.glVertex2d(minX + length, minY);
        GL11.glVertex2d(minX, minY);
        GL11.glVertex2d(minX, minY + length);

        GL11.glVertex2d(maxX, minY);
        GL11.glVertex2d(maxX - length, minY);
        GL11.glVertex2d(maxX, minY);
        GL11.glVertex2d(maxX, minY + length);

        GL11.glVertex2d(minX, maxY);
        GL11.glVertex2d(minX + length, maxY);
        GL11.glVertex2d(minX, maxY);
        GL11.glVertex2d(minX, maxY - length);

        GL11.glVertex2d(maxX, maxY);
        GL11.glVertex2d(maxX - length, maxY);
        GL11.glVertex2d(maxX, maxY);
        GL11.glVertex2d(maxX, maxY - length);

        GL11.glEnd();
    }

    private static void quad(double left, double top, double right, double bottom) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2d(left, top);
        GL11.glVertex2d(right, top);
        GL11.glVertex2d(right, bottom);
        GL11.glVertex2d(left, bottom);
        GL11.glEnd();
    }

    private static void setColor(int argb) {
        GlStateManager.color(((argb >> 16) & 255) / 255F, ((argb >> 8) & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
    }

    private static void setColor(int rgb, float alpha) {
        GlStateManager.color(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F, alpha);
    }

    private static void restoreColor() {
        GlStateManager.resetColor();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void drawString(String text, double x, double y, int color) {
        mc.fontRendererObj.drawStringWithShadow(text, (float) x, (float) y, color);
        restoreColor();
    }

    private int getStringWidth(String text) {
        return mc.fontRendererObj.getStringWidth(text);
    }

    private int getFontHeight() {
        return mc.fontRendererObj.FONT_HEIGHT;
    }
}