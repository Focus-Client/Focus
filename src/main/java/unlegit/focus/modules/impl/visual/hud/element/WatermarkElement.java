package unlegit.focus.modules.impl.visual.hud.element;

import unlegit.focus.modules.impl.visual.hud.HudBorders;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import unlegit.focus.Focus;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudElement;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.render.Render2DUtils;

public final class WatermarkElement implements HudElement {

    // TODO: Make Adjust and Atmosphere text watermark modes
    private static final ResourceLocation LOGO_LOCATION = new ResourceLocation("focus/gui/logo.png");

    private HudModule.WatermarkMode watermarkMode;

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.watermarkMode.getValue() == HudModule.WatermarkMode.LOGO
                || !HudModule.watermark.getValue().isEmpty();
    }

    @Override
    public void render(HudContext context) {
        watermarkMode = HudModule.watermarkMode.getValue();
        
        String mark = HudModule.watermark.getValue();
        if (mark.isEmpty() && HudModule.watermarkMode.getValue() != HudModule.WatermarkMode.LOGO) {
            return;
        }

        String prefix = "§l" + mark.charAt(0);
        String rest = new ChatComponentText(mark.substring(1)).getFormattedText();
        float preWidth = context.font().getStringWidth(prefix + "§r" + mark.charAt(1))
                - context.font().getStringWidth(prefix)
                - context.font().getStringWidth(mark.substring(1, 2));
        
        GuiScale.push(2.0D, 2.0D, context.scale());

        try {
            drawMark(context, prefix, rest, preWidth, mark);
        } finally {
            GuiScale.pop();
        }
    }

    private void drawMark(HudContext context, String prefix, String rest, float preWidth, String mark) {
        switch (HudModule.watermarkMode.getValue()) {
            case LOGO:
                if (HudModule.watermarkGradient.getValue()) {
                    drawGradientString(context, FontUtils.getFont("focus-bold", 64, (float) HudModule.scale()), "§l" + Focus.NAME.charAt(0),
                            0, -5, ColorUtils.getGradientEnd().getRGB(), ColorUtils.getGradientStart().getRGB());
                } else {
                    FontUtils.getFont("focus-bold", 64, (float) HudModule.scale()).drawStringWithShadow("§l" + Focus.NAME.charAt(0),
                            1, -5, ColorUtils.getColor().getRGB());
                }
                FontUtils.getFont("focus-bold", 64, (float) HudModule.scale()).drawStringWithShadow(new ChatComponentText(Focus.NAME.substring(1)).getFormattedText(), FontUtils.getFont("focus-bold", 64, (float) HudModule.scale()).getStringWidth("\u00a7l" + Focus.NAME.charAt(0)) + 0, -5, 0xFFFFFFFF);
                break;
            case FOCUS: {
                String server = context.minecraft().isSingleplayer()
                        ? "Single Player"
                        : context.minecraft().getCurrentServerData() != null
                        ? context.minecraft().getCurrentServerData().serverIP : "Unknown";
                String fullText = mark + " - " + server;
                String text = " - " + server;

                int textWidth = context.font().getStringWidth(fullText);
                int textHeight = context.font().getHeight();

                int panelRight = textWidth + 6;
                int panelBottom = textHeight + 6;

                Gui.drawRect(2, 2, panelRight, panelBottom, BgColors.MAIN.getRGB());
                HudBorders.box(2, 2, panelRight - 2, panelBottom - 2);
                Render2DUtils.drawCenteredGradientRect(2, 2, panelRight, 1, ColorUtils.getGradientStart().getRGB(), ColorUtils.getGradientEnd().getRGB());

                context.font().drawStringWithShadow(prefix, 4, 4, ColorUtils.getColor().getRGB());
                context.font().drawStringWithShadow(rest, 4 + context.font().getStringWidth(prefix) + preWidth, 4, 0xFFFFFFFF);
                context.font().drawStringWithShadow(text, 4 + context.font().getStringWidth(mark), 4, 0xFFFFFFFF);
                break;
            }
            case SIMPLE:
                context.font().drawStringWithShadow(prefix, 3, 2, ColorUtils.getColor().getRGB());
                context.font().drawStringWithShadow(rest, 3 + context.font().getStringWidth(prefix) + preWidth, 2, 0xFFFFFFFF);
                break;
        }
    }

    // watermark gradient
    // gradient is inverted from the actual current theme, but it looks better that way imo
    private static void drawGradientString(HudContext context, CustomFontRenderer font, String text,
                                           float x, float y, int start, int end) {
        float width = font.getStringWidthF(text);

        if (width <= 0.0F) {
            return;
        }

        ScaledResolution resolution = new ScaledResolution(context.minecraft());
        int factor = resolution.getScaleFactor();
        int screenHeight = resolution.getScaledHeight() * factor;
        int slices = Math.clamp((int) width, 2, 48); // 48 is amount of slices

        GL11.glEnable(GL11.GL_SCISSOR_TEST);

        for (int i = 0; i < slices; i++) {
            int left = (int) Math.floor(GuiScale.toScreenX(x + width * i / slices) * factor);
            int right = (int) Math.ceil(GuiScale.toScreenX(x + width * (i + 1) / slices) * factor);

            GL11.glScissor(left, 0, Math.max(1, right - left), screenHeight);
            font.drawStringWithShadow(text, x, y, ColorUtils.interpolateColor(start, end, (float) i / (slices - 1)));
        }

        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }
}
