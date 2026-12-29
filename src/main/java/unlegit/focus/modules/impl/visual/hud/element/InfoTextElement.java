package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.Focus;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudElement;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.misc.Date;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.Collection;
import java.util.List;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public class InfoTextElement implements HudElement {

    private static final Color SPEED_COLOR = new Color(220, 220, 222);
    private static final Color BPS_COLOR = new Color(160, 160, 160);

    private static final int SPEED_COLOR_RGB = SPEED_COLOR.getRGB();
    private static final int BPS_COLOR_RGB = BPS_COLOR.getRGB();

    // potion hud
    private static final int RIGHT_PADDING = 2;
    private static final int BOTTOM_PADDING = 2;
    private static final int LINE_GAP = 2;
    private static final int ICON_GAP = 2;
    private static final int ICON_TEXTURE_SIZE = 18;
    private static final long DATE_REFRESH_MS = 1000L;
    private static final ResourceLocation INVENTORY_TEXTURE = new ResourceLocation("textures/gui/container/inventory.png");
    private static final Gui GUI = new Gui();

    private final PotionEntry[] entryPool = new PotionEntry[Potion.potionTypes.length];
    private final PotionEntry[] activeEntries = new PotionEntry[Potion.potionTypes.length];
    private final StringBuilder speedBuilder = new StringBuilder(16);

    private int x = 2;
    private double y;
    private double bpsValue;

    private int speedHundredths;
    private String speedText = "0.00";
    private String speedPaddedText = "0.00 ";
    private String speedLine = "Speed:\u00a7f 0.00 b/s";

    private int lastFps = -1;
    private String fpsLine = "";

    private long lastDateRefresh;
    private String dateText = "";
    private String datePaddedText = "";

    private int lastDisplayWidth = -1;
    private int lastDisplayHeight = -1;
    private int lastGuiScale = -1;
    private boolean lastUnicode;

    public ScaledResolution sr;
    private Rectangle2D lastPotionBounds;

    public void update(HudContext hud) {

        refreshResolution();

        if (mc.thePlayer == null) {
            return;
        }

        double deltaX = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double deltaZ = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        bpsValue = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) * 20.0 * mc.timer.timerSpeed;

        refreshSpeedText();
        updatePosition(hud);
    }

    private void refreshResolution() {
        int displayWidth = mc.displayWidth;
        int displayHeight = mc.displayHeight;
        int guiScale = mc.gameSettings.guiScale;
        boolean unicode = mc.isUnicode();

        if (sr != null
                && displayWidth == lastDisplayWidth
                && displayHeight == lastDisplayHeight
                && guiScale == lastGuiScale
                && unicode == lastUnicode) {
            return;
        }

        sr = new ScaledResolution(mc);
        lastDisplayWidth = displayWidth;
        lastDisplayHeight = displayHeight;
        lastGuiScale = guiScale;
        lastUnicode = unicode;
    }

    private void refreshSpeedText() {
        int hundredths = (int) Math.round(bpsValue * 100.0);

        if (hundredths == speedHundredths) {
            return;
        }

        speedHundredths = hundredths;

        int fraction = hundredths % 100;
        speedBuilder.setLength(0);
        speedBuilder.append(hundredths / 100).append('.');
        if (fraction < 10) {
            speedBuilder.append('0');
        }
        speedBuilder.append(fraction);

        speedText = speedBuilder.toString();
        speedPaddedText = speedText + " ";
        speedLine = "Speed:\u00a7f " + speedText + " b/s";
    }

    private void refreshFpsLine() {
        int fps = mc.getDebugFPS();

        if (fps == lastFps) {
            return;
        }

        lastFps = fps;
        fpsLine = "FPS: \u00a7f" + fps;
    }

    private void refreshDate() {
        long now = System.currentTimeMillis();

        if (!dateText.isEmpty() && now - lastDateRefresh < DATE_REFRESH_MS) {
            return;
        }


        lastDateRefresh = now;
        dateText = Date.getDate();
        datePaddedText = Focus.USERNAME + " ";
    }

    private void updatePosition(HudContext hud) {
        boolean chatOpen = mc.currentScreen instanceof GuiChat;
        int lineHeight = hud.font().getHeight() + 2;
        int lineCount;

        lineCount = 2;

        double targetY = chatOpen
                ? sr.getScaledHeight() + (lineCount + 1) * lineHeight
                : sr.getScaledHeight();

        if (y == 0.0D) {
            y = targetY;
        }

        double speedFactor = 0.05D;
        y += (targetY - y) * speedFactor;
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.infoText.getValue();
    }

    public void render(HudContext hud) {
        lastPotionBounds = null;

        update(hud);

        switch (HudModule.infoTextMode.getValue()) {
            case NEW:
                GuiScale.push(x, sr.getScaledHeight(), hud.scale());

                try {
                    renderNew(hud);
                } finally {
                    GuiScale.pop();
                }
                break;
            case OLD:
                GuiScale.push(x, sr.getScaledHeight(), hud.scale());

                try {
                    renderOld(hud);
                } finally {
                    GuiScale.pop();
                }
                break;
            default:
                break;
        }

        if (HudModule.potionHud.getValue()) {
            GuiScale.push(sr.getScaledWidth(), sr.getScaledHeight(), hud.scale());

            try {
                renderPotions(hud);
            } finally {
                GuiScale.pop();
            }
        }
    }

    @Override
    public List<Rectangle2D> notificationAreas() {
        return lastPotionBounds == null ? List.of() : List.of(lastPotionBounds);
    }

    private void renderPotions(HudContext hud) {
        if (mc.thePlayer == null) {
            return;
        }

        Collection<PotionEffect> effects = mc.thePlayer.getActivePotionEffects();
        if (effects.isEmpty()) {
            return;
        }

        CustomFontRenderer font = hud.font(0.9F);
        float iconSize = font.getHeight();
        float maxWidth = 0.0F;
        int count = 0;

        for (PotionEffect effect : effects) {
            int id = effect.getPotionID();
            Potion potion = Potion.potionTypes[id];
            if (potion == null) {
                continue;
            }

            PotionEntry entry = entryPool[id];
            if (entry == null) {
                entry = new PotionEntry(potion);
                entryPool[id] = entry;
            }

            entry.refresh(effect);
            entry.width = iconSize + ICON_GAP + font.getStringWidth(entry.name);
            maxWidth = Math.max(maxWidth, entry.width);

            int index = count++;
            while (index > 0 && activeEntries[index - 1].width > entry.width) {
                activeEntries[index] = activeEntries[index - 1];
                index--;
            }
            activeEntries[index] = entry;
        }

        float rowY = sr.getScaledHeight() - BOTTOM_PADDING - iconSize;
        for (int i = count - 1; i >= 0; i--) {
            PotionEntry entry = activeEntries[i];
            float rowX = sr.getScaledWidth() - RIGHT_PADDING - entry.width;

            if (entry.potion.hasStatusIcon()) {
                drawIcon(entry.potion, rowX, rowY, iconSize);
            }

            font.drawStringWithShadow(
                    entry.name,
                    rowX + iconSize + ICON_GAP,
                    rowY,
                    entry.potion.getLiquidColor()
            );

            rowY -= iconSize + LINE_GAP;
        }

        if (count == 0) {
            return;
        }

        double scale = hud.scale();
        double height = iconSize + (count - 1.0D) * (iconSize + LINE_GAP);

        lastPotionBounds = new Rectangle2D.Double(
                sr.getScaledWidth() - (RIGHT_PADDING + maxWidth) * scale,
                sr.getScaledHeight() - (BOTTOM_PADDING + height) * scale,
                maxWidth * scale,
                height * scale
        );
    }

    private void drawIcon(Potion potion, float iconX, float iconY, float size) {
        int index = potion.getStatusIconIndex();
        float scale = size / ICON_TEXTURE_SIZE;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, FadeComponent.multiplier());
        mc.getTextureManager().bindTexture(INVENTORY_TEXTURE);
        GlStateManager.translate(iconX, iconY, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        GUI.drawTexturedModalRect(
                0,
                0,
                index % 8 * ICON_TEXTURE_SIZE,
                198 + index / 8 * ICON_TEXTURE_SIZE,
                ICON_TEXTURE_SIZE,
                ICON_TEXTURE_SIZE
        );
        GlStateManager.popMatrix();
    }

    private void renderNew(HudContext hud) {
        refreshDate();

        int lineHeight = hud.font().getHeight() + 2;

        hud.font().drawStringWithShadow(
                speedText,
                x,
                (float) y - lineHeight * 2,
                SPEED_COLOR_RGB
        );

        hud.font(0.8F).drawStringWithShadow(
                "B/s",
                x + hud.font().getStringWidth(speedPaddedText),
                (float) y + 2 - lineHeight * 2,
                BPS_COLOR_RGB
        );

        hud.font().drawStringWave(
                Focus.USERNAME,
                x,
                (float) y - lineHeight,
                true
        );

        hud.font(0.9F).drawStringWithShadow(
                dateText,
                x + hud.font().getStringWidth(datePaddedText),
                (float) y - lineHeight + 1.5F,
                SPEED_COLOR_RGB
        );
    }

    private void renderOld(HudContext hud) {
        refreshFpsLine();

        int lineHeight = hud.font().getHeight() + 2;

        hud.font().drawStringWithShadow(
                speedLine,
                x,
                (float) (y - lineHeight),
                ColorUtils.getWaveColor(1)
        );

        hud.font().drawStringWithShadow(
                fpsLine,
                x,
                (float) (y - 2 * lineHeight),
                ColorUtils.getWaveColor(0)
        );
    }

    private static final class PotionEntry {
        private final Potion potion;
        private String name;
        private float width;
        private int lastAmplifier;
        private int lastSecond;

        private PotionEntry(Potion potion) {
            this.potion = potion;
        }

        private void refresh(PotionEffect effect) {
            int amplifier = effect.getAmplifier();
            int second = effect.getDuration() / 20;

            if (name != null && amplifier == lastAmplifier && second == lastSecond) {
                return;
            }

            lastAmplifier = amplifier;
            lastSecond = second;
            name = I18n.format(
                    potion.getName()) + " " +
                    (amplifier + 1) +
                    " \247w" +
                    Potion.getDurationString(effect);
        }
    }
}