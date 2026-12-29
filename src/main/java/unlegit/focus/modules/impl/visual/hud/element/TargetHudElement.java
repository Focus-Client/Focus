package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.*;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.datatypes.tuples.Pair;
import unlegit.focus.utilities.impl.player.HealthTrackerUtils;
import unlegit.focus.utilities.impl.render.MinecraftAlphaUtils;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class TargetHudElement extends DraggableHudElement implements HudPanel {

    public static final String COMPONENT_KEY = "Target HUD";

    private static final String TITLE = "Target HUD";
    private static final float HEADER_HEIGHT = 12.0F;

    private static final int COLUMNS = 3;
    private static final int MAX_TARGETS = COLUMNS * 2;
    private static final float GAP = 2.0F;

    private static final float FOCUS_WIDTH = 110.0F;
    private static final float FOCUS_HEIGHT = 31.0F;
    private static final float MINECRAFT_WIDTH = 127.0F;
    private static final float MINECRAFT_HEIGHT = 45.0F;
    private static final float MINECRAFT_SCALE = 0.75F;

    private static final float MIN_ALPHA = 0.01F;
    private static final float DEFAULT_DELTA = 1.0F / 60.0F;
    private static final long MAX_DELTA_NANOS = 100_000_000L;
    private static final int MIN_TEXT_ALPHA = 5;
    private static final float HURT_MILLIS = 400.0F;

    private static final float FACE_X = 3F;
    private static final float FACE_Y = 3F;
    private static final float FACE_SIZE = 20.0F;
    private static final float TEXT_X = 25.0F;
    private static final float EDGE_PADDING = 3.0F;
    private static final float NAME_Y = 3.0F;
    private static final float TRACK_X = 2.0F;
    private static final float TRACK_HEIGHT = 4.0F;
    private static final float TRACK_Y = FOCUS_HEIGHT - TRACK_HEIGHT - 2.0F;
    private static final float DIFF_Y = TRACK_Y - TRACK_HEIGHT - EDGE_PADDING;
    private static final float EQUIPMENT_Y = 12.0F;
    private static final float ITEM_SCALE = 0.75F;
    private static final float ITEM_SPACING = 10.0F;

    private static final float MC_BG_ALPHA = 170.0F;
    private static final float MC_TEXT_X = 28.0F;
    private static final float MC_NAME_Y = 4.0F;
    private static final float MC_BAR_Y = 14.0F;
    private static final float MC_BAR_WIDTH = 94.0F;
    private static final float MC_BAR_HEIGHT = 12.0F;
    private static final float MC_HEALTH_TEXT_X = 65.0F;
    private static final float MC_ARMOR_Y = 28.0F;

    private final TargetEntry[] gridEntries = new TargetEntry[MAX_TARGETS];
    private final TargetEntry singleState = new TargetEntry();

    private boolean lastGrid;
    private HudModule.TargetHudMode lastMode = HudModule.TargetHudMode.FOCUS;
    private long lastFrameNanos;

    public TargetHudElement() {
        super(COMPONENT_KEY,
                (new ScaledResolution(mc).getScaledWidth() - FOCUS_WIDTH) / 2.0D,
                (new ScaledResolution(mc).getScaledHeight() - FOCUS_HEIGHT - headerHeight()) / 2.0D,
                FOCUS_WIDTH, FOCUS_HEIGHT + headerHeight(), headerHeight());
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.targetHud.getValue();
    }

    @Override
    public void render(HudContext context) {
        HudModule hud = context.hud();

        if (mc.thePlayer == null || mc.theWorld == null) {
            clearTargets();
            setSize(0.0D, 0.0D);
            return;
        }

        boolean grid = HudModule.targetHudGrid.getValue();
        HudModule.TargetHudMode mode = HudModule.targetHudMode.getValue();

        if (grid != lastGrid || mode != lastMode) {
            clearTargets();
            lastGrid = grid;
            lastMode = mode;
        }

        float cellWidth = cellWidth(mode);
        float cellHeight = cellHeight(mode);
        long now = System.currentTimeMillis();
        float delta = frameDelta();

        GuiScale.push(getX(), getY(), context.scale());

        if (!grid) {
            setSize(cellWidth, cellHeight);
            renderSingle(context, mode, now, delta);
            GuiScale.pop();
            return;
        }

        updateGridEntries(resolveGridTargets(), now, delta);

        int visible = visibleEntryCount();
        int columns = Math.clamp(visible, 1, COLUMNS);
        int rows = Math.max(1, (visible + COLUMNS - 1) / COLUMNS);

        setSize(columns * cellWidth + (columns - 1) * GAP, rows * cellHeight + (rows - 1) * GAP);
        renderGrid(context, mode, cellWidth, cellHeight, now);
        GuiScale.pop();
    }

    private void renderSingle(HudContext context, HudModule.TargetHudMode mode, long now, float delta) {
        EntityLivingBase visibleTarget = resolveSingleTarget();

        if (visibleTarget != null && singleState.entity != visibleTarget) {
            singleState.reset(visibleTarget);
        }

        EntityLivingBase target = visibleTarget != null ? visibleTarget : singleState.entity;

        if (target == null) {
            return;
        }

        if (visibleTarget != null) {
            FadeComponent.fadeIn(singleState);
        } else {
            FadeComponent.fadeOut(singleState);
        }

        if (!FadeComponent.visible(singleState)) {
            if (visibleTarget == null) {
                singleState.clear();
            }

            return;
        }

        singleState.update(now, delta);
        drawTarget(context, mode, target, singleState, now, (float) getX(), (float) getY());
    }

    private void renderGrid(HudContext context, HudModule.TargetHudMode mode, float cellWidth, float cellHeight,
                            long now) {
        float baseX = (float) getX();
        float baseY = (float) getY();
        int index = 0;

        for (TargetEntry entry : gridEntries) {
            if (!isVisible(entry)) {
                continue;
            }

            float x = baseX + (index % COLUMNS) * (cellWidth + GAP);
            float y = baseY + (index / COLUMNS) * (cellHeight + GAP);

            drawTarget(context, mode, entry.entity, entry, now, x, y);
            index++;
        }
    }

    private int visibleEntryCount() {
        int count = 0;

        for (TargetEntry entry : gridEntries) {
            if (isVisible(entry)) {
                count++;
            }
        }

        return count;
    }

    private static boolean isVisible(TargetEntry entry) {
        return entry != null && entry.entity != null && FadeComponent.alpha(entry) >= MIN_ALPHA;
    }

    private void updateGridEntries(List<EntityLivingBase> targets, long now, float delta) {
        for (TargetEntry entry : gridEntries) {
            if (entry != null) {
                entry.present = false;
            }
        }

        for (EntityLivingBase target : targets) {
            TargetEntry entry = findEntry(target);

            if (entry == null) {
                entry = createEntry(target);
            }

            if (entry != null) {
                entry.present = true;
            }
        }

        for (int slot = 0; slot < gridEntries.length; slot++) {
            TargetEntry entry = gridEntries[slot];

            if (entry == null) {
                continue;
            }

            if (entry.present) {
                FadeComponent.fadeIn(entry);
            } else {
                FadeComponent.fadeOut(entry);
            }

            if (!entry.present && !FadeComponent.visible(entry)) {
                entry.clear();
                gridEntries[slot] = null;
            } else {
                entry.update(now, delta);
            }
        }
    }

    private TargetEntry findEntry(EntityLivingBase target) {
        for (TargetEntry entry : gridEntries) {
            if (entry != null && entry.entity == target) {
                return entry;
            }
        }

        return null;
    }

    private TargetEntry createEntry(EntityLivingBase target) {
        int slot = -1;
        float lowestAlpha = Float.MAX_VALUE;

        for (int i = 0; i < gridEntries.length; i++) {
            TargetEntry entry = gridEntries[i];

            if (entry == null) {
                slot = i;
                break;
            }

            if (!entry.present && FadeComponent.alpha(entry) < lowestAlpha) {
                lowestAlpha = FadeComponent.alpha(entry.entity);
                slot = i;
            }
        }

        if (slot == -1) {
            return null;
        }

        TargetEntry entry = new TargetEntry();
        entry.reset(target);
        gridEntries[slot] = entry;
        return entry;
    }

    private void drawTarget(HudContext context, HudModule.TargetHudMode mode, EntityLivingBase target,
                            TargetEntry state, long now, float x, float y) {
        switch (mode) {
            case FOCUS -> drawFocus(context, target, state, now, x, y);
            case MINECRAFT -> drawMinecraft(context, target, state, x, y);
        }
    }

    private void drawHeader(CustomFontRenderer font, float width, float alpha) {
        int textAlpha = scaled(255.0F, alpha);
        panelHeader(font, TITLE, width, HEADER_HEIGHT,
                argb(GuiAccent.accentDarker(), alpha), argb(GuiAccent.accentDarkest(), alpha),
                (textAlpha << 24) | 0xFFFFFF);
    }

    private void drawFocus(HudContext context, EntityLivingBase target, TargetEntry state, long now,
                           float x, float y) {
        CustomFontRenderer nameFont = font(context, "focus", 18);
        CustomFontRenderer diffFont = font(context, "focus", 14);

        if (nameFont == null || diffFont == null) {
            return;
        }

        float header = headerHeight();
        float alpha = FadeComponent.alpha(state);
        float maxHealth = Math.max(1.0F, HealthTrackerUtils.getMaxHealth(target));
        float health = clamp01(state.displayHealth / maxHealth);
        float stagger = Math.max(health, clamp01(state.previousDisplayHealth / maxHealth));

        Pair<Color, Color> colors = ColorUtils.getGradient();
        Color darkFirst = colors.getFirst().darker();
        Color darkSecond = colors.getSecond().darker();

        HudTransform.push(x, y);

        try {
            if (header > 0.0F) {
                drawHeader(nameFont, FOCUS_WIDTH, alpha);
            }

            GlStateManager.translate(0.0D, header, 0.0D);

            Gui.drawRect2(0, 0, FOCUS_WIDTH, FOCUS_HEIGHT, (scaled(160.0F, alpha) << 24) | 0x0F0F0F);

            if (target instanceof AbstractClientPlayer player) {
                renderPlayerFace(player, state.tintAmount(now), alpha);
            } else {
                render3DEntity(target, 12.0F, 22.0F, 10.0F, alpha);
            }

            float trackWidth = FOCUS_WIDTH - TRACK_X * 2.0F;
            float fillX = TRACK_X + 0.5F;
            float fillY = TRACK_Y + 0.5F;
            float fillHeight = TRACK_HEIGHT - 1.0F;

            fillRect(TRACK_X, TRACK_Y, trackWidth, TRACK_HEIGHT, (scaled(140.0F, alpha) << 24) | 0x1E1E20);
            fillRect(fillX, fillY, trackWidth - 1.0F, fillHeight, (scaled(255.0F, alpha) << 24) | 0x1E1E20);

            gradient(fillX, fillY, trackWidth * stagger - 1.0F, fillHeight,
                    argb(darkFirst, alpha), argb(lerp(darkFirst, darkSecond, stagger), alpha));

            float healthWidth = Math.max(0.0F, trackWidth * health - 1.0F);
            Render2DUtils.drawCenteredGradientRect(fillX, fillY, fillX + healthWidth, fillY + fillHeight,
                    argb(GuiAccent.accentDarker(), alpha), argb(GuiAccent.accentDarkest(), alpha));

            int textAlpha = scaled(255.0F, alpha);

            if (textAlpha >= MIN_TEXT_ALPHA) {
                nameFont.drawStringWithShadow(HudText.truncate(nameFont, target.getName(), 83.0F),
                        TEXT_X, NAME_Y, (textAlpha << 24) | 0xFFFFFF);

                float healthDiff = mc.thePlayer.getHealth() - Math.max(0.0F, HealthTrackerUtils.getHealth(target));
                int diffAlpha = scaled(160.0F, alpha);

                if (healthDiff != 0.0F && diffAlpha >= MIN_TEXT_ALPHA) {
                    String diffText = String.format(Locale.US, "%+.1f", healthDiff);
                    diffFont.drawStringWithShadow(diffText, FOCUS_WIDTH - EDGE_PADDING - diffFont.getStringWidth(diffText),
                            diffFont.getNameFontTTF() == "mc" ? DIFF_Y - 4 : DIFF_Y, (diffAlpha << 24) | 0xFFFFFF);
                }

                renderEquipment(target, TEXT_X, EQUIPMENT_Y, alpha);
            }

            GlStateManager.translate(0.0D, -header, 0.0D);

            panelBorder(FOCUS_WIDTH, FOCUS_HEIGHT + header, header, alpha);
        } finally {
            HudTransform.pop();
        }
    }

    private void drawMinecraft(HudContext context, EntityLivingBase target, TargetEntry state, float x, float y) {
        float header = headerHeight();
        float alpha = FadeComponent.alpha(state);
        float health = target.isEntityAlive() ? HealthTrackerUtils.getHealth(target) : 0.0F;
        float maxHealth = Math.max(1.0F, HealthTrackerUtils.getMaxHealth(target));
        float healthPercentage = clamp01(state.displayHealth / maxHealth);
        float width = MINECRAFT_WIDTH * MINECRAFT_SCALE;
        float height = MINECRAFT_HEIGHT * MINECRAFT_SCALE + header;

        int healthRGB = Color.HSBtoRGB(healthPercentage / 3.0F, 1.0F, 1.0F);
        int textAlpha = scaled(255.0F, alpha);
        String nameText = mc.fontRendererObj.trimStringToWidth(target.getName(),
                (int) (MINECRAFT_WIDTH - MC_TEXT_X - 4.0F));
        String healthText = String.valueOf(Math.round(health / 2.0F * 100.0F) / 100.0);

        HudTransform.push(x, y);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        try {
            if (header > 0.0F) {
                drawHeader(font(context, "focus", 18), width, alpha);
            }

            HudTransform.push(0.0D, header, MINECRAFT_SCALE);

            try {
                Gui.drawRect(0, 0, MINECRAFT_WIDTH, MINECRAFT_HEIGHT, scaled(MC_BG_ALPHA, alpha) << 24);
                Gui.drawRect(MC_TEXT_X, MC_BAR_Y, MC_TEXT_X + MC_BAR_WIDTH * healthPercentage,
                        MC_BAR_Y + MC_BAR_HEIGHT, argb(healthRGB, alpha));

                render3DEntity(target, 14.0F, 41.0F, 18.0F, alpha);

                GlStateManager.enableTexture2D();
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

                if (textAlpha >= MIN_TEXT_ALPHA) {
                    mc.fontRendererObj.drawStringWithShadow(nameText, MC_TEXT_X, MC_NAME_Y, (textAlpha << 24) | 0xFFFFFF);
                    mc.fontRendererObj.drawStringWithShadow(healthText, MC_HEALTH_TEXT_X, MC_BAR_Y + 2.0F,
                            (textAlpha << 24) | (healthRGB & 0xFFFFFF));
                    renderEquipment(target, MC_TEXT_X, MC_ARMOR_Y, alpha);
                }
            } finally {
                HudTransform.pop();
            }

            panelBorder(width, height, header, alpha);
        } finally {
            GlStateManager.disableBlend();
            HudTransform.pop();
        }
    }

    private static CustomFontRenderer font(HudContext context, String name, int size) {
        return FontUtils.getFont(HudModule.customFont.getValue() ? name : "mc", size, (float) HudModule.scale());
    }

    private EntityLivingBase resolveSingleTarget() {
        if (mc.thePlayer != null && mc.currentScreen instanceof GuiChat) {
            return mc.thePlayer;
        }

        KillAuraModule killAura = killAura();

        if (killAura == null || !killAura.isEnabled()) {
            return null;
        }

        if (isValidTarget(KillAuraModule.target)) {
            return KillAuraModule.target;
        }

        for (EntityLivingBase candidate : killAura.targetList) {
            if (isValidTarget(candidate)) {
                return candidate;
            }
        }

        return null;
    }

    private List<EntityLivingBase> resolveGridTargets() {
        KillAuraModule killAura = killAura();
        List<EntityLivingBase> targets = new ArrayList<>(MAX_TARGETS);

        if (killAura != null && killAura.isEnabled()) {
            for (EntityLivingBase candidate : killAura.targetList) {
                if (targets.size() >= MAX_TARGETS) {
                    break;
                }

                if (isValidTarget(candidate) && !targets.contains(candidate)) {
                    targets.add(candidate);
                }
            }
        }

        if (targets.isEmpty() && mc.currentScreen instanceof GuiChat && mc.thePlayer != null) {
            return Collections.singletonList(mc.thePlayer);
        }

        return targets;
    }

    private static KillAuraModule killAura() {
        return Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
    }

    private static boolean isValidTarget(EntityLivingBase target) {
        return target != null && target != mc.thePlayer && target.worldObj == mc.theWorld && target.isEntityAlive();
    }

    private void clearTargets() {
        for (int i = 0; i < gridEntries.length; i++) {
            if (gridEntries[i] != null) {
                gridEntries[i].clear();
                gridEntries[i] = null;
            }
        }

        singleState.clear();
    }

    private float frameDelta() {
        long now = System.nanoTime();
        long previous = lastFrameNanos;
        lastFrameNanos = now;

        return previous == 0L ? DEFAULT_DELTA : Math.min(now - previous, MAX_DELTA_NANOS) / 1_000_000_000.0F;
    }

    private static float headerHeight() {
        return HudModule.targetHudHeader.getValue() ? HEADER_HEIGHT : 0.0F;
    }

    private static float cellWidth(HudModule.TargetHudMode mode) {
        return mode == HudModule.TargetHudMode.MINECRAFT ? MINECRAFT_WIDTH * MINECRAFT_SCALE : FOCUS_WIDTH;
    }

    private static float cellHeight(HudModule.TargetHudMode mode) {
        float body = mode == HudModule.TargetHudMode.MINECRAFT ? MINECRAFT_HEIGHT * MINECRAFT_SCALE : FOCUS_HEIGHT;
        return body + headerHeight();
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static int scaled(float base, float alpha) {
        return Math.max(0, Math.min(255, (int) (base * alpha)));
    }

    private static int argb(Color color, float alpha) {
        return (scaled(color.getAlpha(), alpha) << 24) | (color.getRGB() & 0x00FFFFFF);
    }

    private static int argb(int rgb, float alpha) {
        return (scaled(255.0F, alpha) << 24) | (rgb & 0x00FFFFFF);
    }

    private static Color lerp(Color from, Color to, float t) {
        float f = clamp01(t);
        return new Color(
                (int) (from.getRed() + (to.getRed() - from.getRed()) * f),
                (int) (from.getGreen() + (to.getGreen() - from.getGreen()) * f),
                (int) (from.getBlue() + (to.getBlue() - from.getBlue()) * f),
                (int) (from.getAlpha() + (to.getAlpha() - from.getAlpha()) * f));
    }

    private static void fillRect(float x, float y, float width, float height, int color) {
        gradient(x, y, width, height, color, color);
    }

    private static void gradient(float x, float y, float width, float height, int left, int right) {
        if (width > 0.0F && height > 0.0F) {
            Render2DUtils.drawGradientRect(x, y, x + width, y + height, true, left, right);
        }
    }

    private static void renderPlayerFace(AbstractClientPlayer player, float tintAmount, float alpha) {
        if (alpha <= MIN_ALPHA) {
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1.0F, 1.0F - tintAmount, 1.0F - tintAmount, alpha * FadeComponent.multiplier());

        mc.getTextureManager().bindTexture(player.getLocationSkin());
        Gui.drawScaledCustomSizeModalRect((int) FACE_X, (int) FACE_Y, 8, 8, 8, 8,
                (int) FACE_SIZE, (int) FACE_SIZE, 64.0F, 64.0F);

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    private static void render3DEntity(EntityLivingBase entity, float x, float y, float scale, float alpha) {
        if (alpha <= MIN_ALPHA) {
            return;
        }

        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        float renderYaw = entity.renderYawOffset;
        float prevYawHead = entity.prevRotationYawHead;
        float yawHead = entity.rotationYawHead;

        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.enableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha * FadeComponent.multiplier());
        GlStateManager.translate(x, y, 50.0F);
        GlStateManager.scale(-scale, scale, scale);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(-((float) Math.atan(-entity.rotationPitch / 40.0F)) * 20.0F, 1.0F, 0.0F, 0.0F);

        entity.renderYawOffset = entity.rotationYaw;
        entity.rotationYawHead = entity.rotationYaw;
        entity.prevRotationYawHead = entity.rotationYaw;

        RenderManager renderManager = mc.getRenderManager();
        renderManager.setRenderShadow(false);

        float previousAlpha = MinecraftAlphaUtils.set(alpha * FadeComponent.multiplier());

        try {
            renderManager.renderEntityWithPosYaw(entity, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F);
        } finally {
            MinecraftAlphaUtils.restore(previousAlpha);
            renderManager.setRenderShadow(true);
            entity.renderYawOffset = renderYaw;
            entity.prevRotationYawHead = prevYawHead;
            entity.rotationYawHead = yawHead;
        }

        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();

        if (depthTest) {
            GlStateManager.enableDepth();
        } else {
            GlStateManager.disableDepth();
        }

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void renderEquipment(EntityLivingBase entity, float x, float y, float alpha) {
        if (alpha <= MIN_ALPHA) {
            return;
        }

        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GlStateManager.pushMatrix();
        RenderHelper.enableGUIStandardItemLighting();
        GlStateManager.enableColorMaterial();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        mc.getRenderItem().zLevel = 0.0F;

        float previousAlpha = MinecraftAlphaUtils.set(alpha * FadeComponent.multiplier());

        try {
            float itemX = x;
            ItemStack held = entity.getHeldItem();

            if (held != null) {
                renderItem(held, itemX, y);
                itemX += ITEM_SPACING;
            }

            for (int slot = 3; slot >= 0; slot--) {
                ItemStack armor = entity.getCurrentArmor(slot);

                if (armor != null) {
                    renderItem(armor, itemX, y);
                    itemX += ITEM_SPACING;
                }
            }
        } finally {
            MinecraftAlphaUtils.restore(previousAlpha);
        }

        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
        GlStateManager.enableTexture2D();
        GlStateManager.disableLighting();

        if (depthTest) {
            GlStateManager.enableDepth();
        } else {
            GlStateManager.disableDepth();
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void renderItem(ItemStack stack, float x, float y) {
        float alpha = MinecraftAlphaUtils.get();

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(ITEM_SCALE, ITEM_SCALE, 1.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);

        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, 0, 0);

        if (alpha >= 0.99F) {
            mc.getRenderItem().renderItemOverlayIntoGUI(mc.fontRendererObj, stack, 0, 0, null);
        }

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableAlpha();
        GlStateManager.popMatrix();
    }

    private static final class TargetEntry {
        private EntityLivingBase entity;
        private float displayHealth;
        private float previousDisplayHealth;
        private float lastActualHealth;
        private long hurtAnimStart;
        private boolean present;

        private void reset(EntityLivingBase entity) {
            float health = HealthTrackerUtils.getHealth(entity);

            this.entity = entity;
            this.displayHealth = health;
            this.previousDisplayHealth = health;
            this.lastActualHealth = health;
            this.hurtAnimStart = 0L;
        }

        private void clear() {
            FadeComponent.reset(this);
            this.entity = null;
        }

        private void update(long now, float delta) {
            if (entity == null) {
                return;
            }

            float health = entity.isEntityAlive() ? Math.max(0.0F, HealthTrackerUtils.getHealth(entity)) : 0.0F;

            if (health < lastActualHealth - 0.01F) {
                hurtAnimStart = now;
                previousDisplayHealth = Math.max(previousDisplayHealth, displayHealth);
            }

            lastActualHealth = health;
            displayHealth += (health - displayHealth) * Math.min(1.0F, delta * 10.0F);

            if (previousDisplayHealth > displayHealth) {
                previousDisplayHealth += (displayHealth - previousDisplayHealth) * Math.min(1.0F, delta * 2.5F);
            } else {
                previousDisplayHealth = displayHealth;
            }
        }

        private float tintAmount(long now) {
            return Math.max(0.0F, 1.0F - (now - hurtAnimStart) / HURT_MILLIS) * 0.7F;
        }
    }
}