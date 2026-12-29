package unlegit.focus.core.font;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

public class CustomFontRenderer extends CustomFont {

    private static final String FONT_DIRECTORY = "focus/fonts/";
    private static final String[] FONT_EXTENSIONS = {".ttf", ".otf", ".TTF", ".OTF"};
    private static final String FORMAT_CODES = "0123456789abcdefklmnor";
    private static final char FORMAT_CHAR = '\u00A7';
    private static final double TEXT_Y_BIAS = 2.0D;
    private static final float VANILLA_CAP_HEIGHT = 7.0F;
    private static final int[] COLOR_CODES = createColorCodes();

    private final String nameFontTTF;
    private final boolean useMinecraftFont;

    public CustomFontRenderer(Font font, boolean antiAlias, boolean fractionalMetrics) {
        super(font, antiAlias, fractionalMetrics);
        this.nameFontTTF = null;
        this.useMinecraftFont = false;
    }

    public CustomFontRenderer(String nameFontTTF, float size, int fontType, boolean antiAlias, boolean fractionalMetrics) {
        this(nameFontTTF, size, fontType, antiAlias, fractionalMetrics, computeResolution());
    }

    public CustomFontRenderer(String nameFontTTF, float size, int fontType, boolean antiAlias,
                              boolean fractionalMetrics, float resolution) {
        super(loadFont(nameFontTTF, size, fontType), fontType, antiAlias, fractionalMetrics, resolution);
        this.nameFontTTF = nameFontTTF;
        this.useMinecraftFont = isMinecraftFont(nameFontTTF);
    }

    public String getNameFontTTF() {
        return nameFontTTF;
    }

    public float drawString(String text, float x, float y, int color) {
        return drawString(text, x, y, color, false);
    }

    public float drawString(String text, double x, double y, int color) {
        return drawString(text, x, y, color, false);
    }

    public float drawStringWithShadow(String text, float x, float y, int color) {
        if (text == null) {
            return 0.0F;
        }

        if (useMinecraftFont) {
            return vanilla().drawString(text, x, y + 1, color, true);
        }

        drawString(text, x + 0.5D, y + 0.5D, color, true);
        return drawString(text, x, y, color, false);
    }

    public float drawStringWave(String text, float x, float y, boolean shadow) {
        if (text == null) {
            return 0.0F;
        }

        float drawX = x;
        int visibleIndex = 0;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == FORMAT_CHAR && i + 1 < text.length()) {
                i++;
                continue;
            }

            String character = String.valueOf(c);
            int color = ColorUtils.getWaveColor(visibleIndex++);

            if (shadow) {
                drawStringWithShadow(character, drawX, y, color);
            } else {
                drawString(character, drawX, y, color);
            }

            drawX += getStringWidthF(character);
        }

        return drawX;
    }

    public float drawCenteredStringWithShadow(String text, float x, float y, int color) {
        return drawStringWithShadow(text, x - getStringWidthF(text) / 2.0F, y, color);
    }

    public float drawCenteredString(String text, float x, float y, int color) {
        return drawString(text, x - getStringWidthF(text) / 2.0F, y, color, false);
    }

    public float drawCenteredString(String text, double x, double y, int color) {
        return drawString(text, x - getStringWidthF(text) / 2.0D, y, color, false);
    }

    public void drawStringWithOutline(String text, double x, double y, int color) {
        int outline = color & 0xFF000000;
        drawString(text, x - 0.5D, y, outline, false);
        drawString(text, x + 0.5D, y, outline, false);
        drawString(text, x, y - 0.5D, outline, false);
        drawString(text, x, y + 0.5D, outline, false);
        drawString(text, x, y, color, false);
    }

    public float drawString(String text, double x, double y, int color, boolean shadow) {
        if (text == null) {
            return 0.0F;
        }

        if (useMinecraftFont) {
            return vanilla().drawString(text, (float) x, (float) y + 1, ColorUtils.applyOpacity((color & 0xFC000000) == 0 ? color | 0xFF000000 : color, FadeComponent.multiplier()), shadow);
        }

        if ((color & 0xFC000000) == 0) {
            color |= 0xFF000000;
        }

        if (shadow) {
            color = shadowColor(color);
        }

        prepare(text);

        int length = text.length();
        int currentColor = color;
        boolean strikethrough = false;
        boolean underline = false;
        boolean drawing = false;
        int boundPage = -1;
        double penX = (x - 1.0D) * coordinateScale;
        double penY = (y - TEXT_Y_BIAS) * coordinateScale;
        double runStart = penX;

        GlStateManager.pushMatrix();

        try {
            GlStateManager.scale(1.0D / coordinateScale, 1.0D / coordinateScale, 1.0D);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.enableTexture2D();
            applyColor(currentColor);

            for (int i = 0; i < length; i++) {
                char c = text.charAt(i);

                if (c == FORMAT_CHAR && i + 1 < length) {
                    if (drawing) {
                        GL11.glEnd();
                        drawing = false;
                    }

                    if (strikethrough || underline) {
                        drawLines(runStart, penX, penY, strikethrough, underline);
                    }

                    int index = FORMAT_CODES.indexOf(Character.toLowerCase(text.charAt(i + 1)));
                    i++;

                    if (index < 16) {
                        strikethrough = false;
                        underline = false;

                        if (index < 0) {
                            index = 15;
                        }

                        if (shadow) {
                            index += 16;
                        }

                        currentColor = (color & 0xFF000000) | COLOR_CODES[index];
                        applyColor(currentColor);
                    } else if (index == 18) {
                        strikethrough = true;
                    } else if (index == 19) {
                        underline = true;
                    } else if (index == 21) {
                        strikethrough = false;
                        underline = false;
                        currentColor = color;
                        applyColor(currentColor);
                    }

                    runStart = penX;
                    continue;
                }

                Glyph glyph = getGlyph(c);

                if (glyph.delegate) {
                    if (drawing) {
                        GL11.glEnd();
                        drawing = false;
                    }

                    penX += drawVanilla(c, penX, penY, currentColor);
                    applyColor(currentColor);
                    boundPage = -1;
                    continue;
                }

                if (glyph.visible()) {
                    if (glyph.page != boundPage) {
                        if (drawing) {
                            GL11.glEnd();
                            drawing = false;
                        }

                        bindPage(glyph.page);
                        boundPage = glyph.page;
                    }

                    if (!drawing) {
                        GL11.glBegin(GL11.GL_QUADS);
                        drawing = true;
                    }

                    drawGlyph(glyph, penX, penY);
                }

                penX += step(glyph);
            }

            if (drawing) {
                GL11.glEnd();
                drawing = false;
            }

            if (strikethrough || underline) {
                drawLines(runStart, penX, penY, strikethrough, underline);
            }
        } finally {
            if (drawing) {
                GL11.glEnd();
            }

            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        }

        return (float) (penX / coordinateScale);
    }

    @Override
    public float getStringWidthF(String text) {
        if (text == null) {
            return 0.0F;
        }

        if (useMinecraftFont) {
            return vanilla().getStringWidth(text);
        }

        float width = 0.0F;
        int length = text.length();

        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);

            if (c == FORMAT_CHAR && i + 1 < length) {
                i++;
                continue;
            }

            Glyph glyph = getGlyph(c);
            width += glyph.delegate ? vanillaAdvance(c) : step(glyph);
        }

        return width / coordinateScale;
    }

    /** Width of a single character, in screen pixels. Matches {@link #getStringWidthF}. */
    public float charWidthF(char c) {
        if (useMinecraftFont) {
            return vanilla().getCharWidth(c);
        }

        return step(getGlyph(c)) / coordinateScale;
    }

    @Override
    public int getHeight() {
        return useMinecraftFont ? vanilla().FONT_HEIGHT : super.getHeight();
    }

    public float getMiddleOfBox(float height) {
        return height / 2f - getHeight() / 2f;
    }

    private void prepare(String text) {
        int length = text.length();

        for (int i = 0; i < length; i++) {
            char c = text.charAt(i);

            if (c == FORMAT_CHAR && i + 1 < length) {
                i++;
                continue;
            }

            getGlyph(c);
        }
    }

    private double drawVanilla(char c, double penX, double penY, int color) {
        FontRenderer renderer = vanilla();
        String text = String.valueOf(c);
        float scale = vanillaScale();

        GlStateManager.pushMatrix();
        GlStateManager.translate(penX, penY + ascent, 0.0D);
        GlStateManager.scale(2.0F * scale, 2.0F * scale, 1.0F);
        renderer.drawString(text, 0.0F, -VANILLA_CAP_HEIGHT, color, false);
        GlStateManager.popMatrix();

        return renderer.getStringWidth(text) * 2.0D * scale;
    }

    private float vanillaAdvance(char c) {
        return vanilla().getStringWidth(String.valueOf(c)) * 2.0F * vanillaScale();
    }

    private float vanillaScale() {
        return capHeight / (VANILLA_CAP_HEIGHT * 2.0F);
    }

    private void drawLines(double from, double to, double top, boolean strikethrough, boolean underline) {
        if (to <= from) {
            return;
        }

        double thickness = Math.max(2.0D * resolution, capHeight / 10.0D);

        GlStateManager.disableTexture2D();
        GL11.glBegin(GL11.GL_QUADS);

        if (strikethrough) {
            double center = top + ascent + capCenter;
            fillRect(from, center - thickness / 2.0D, to, center + thickness / 2.0D);
        }

        if (underline) {
            double line = top + ascent + thickness;
            fillRect(from, line, to, line + thickness);
        }

        GL11.glEnd();
        GlStateManager.enableTexture2D();
    }

    private static void fillRect(double x0, double y0, double x1, double y1) {
        GL11.glVertex2d(x0, y0);
        GL11.glVertex2d(x0, y1);
        GL11.glVertex2d(x1, y1);
        GL11.glVertex2d(x1, y0);
    }

    private static void applyColor(int color) {
        GlStateManager.color((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F, (color >>> 24 & 0xFF) / 255.0F * FadeComponent.multiplier());
    }

    private static int shadowColor(int color) {
        int alpha = (color >>> 24) * 200 / 255;
        return (alpha << 24) | ((color & 0xFCFCFC) >> 2);
    }

    private static FontRenderer vanilla() {
        return Minecraft.getMinecraft().fontRendererObj;
    }

    private static int[] createColorCodes() {
        int[] codes = new int[32];

        for (int index = 0; index < 32; index++) {
            int base = (index >> 3 & 0x1) * 85;
            int red = (index >> 2 & 0x1) * 170 + base;
            int green = (index >> 1 & 0x1) * 170 + base;
            int blue = (index & 0x1) * 170 + base;

            if (index == 6) {
                red += 85;
            }

            if (index >= 16) {
                red /= 4;
                green /= 4;
                blue /= 4;
            }

            codes[index] = (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
        }

        return codes;
    }

    public static float computeResolution() {
        Minecraft mc = Minecraft.getMinecraft();

        if (mc == null || mc.gameSettings == null || mc.getLanguageManager() == null) {
            return 1.0F;
        }

        float scale = new ScaledResolution(mc).getScaleFactor() / 2.0F;
        return Math.max(1.0F, Math.min(2.0F, scale));
    }

    private static boolean isMinecraftFont(String name) {
        return name != null && name.equalsIgnoreCase("mc");
    }

    private static Font loadFont(String name, float size, int fontType) {
        if (isMinecraftFont(name)) {
            return new Font(Font.DIALOG, fontType, Math.max((int) size, 1));
        }

        return getFontFromTTF(resolveFontLocation(name), size, fontType);
    }

    public static ResourceLocation resolveFontLocation(String name) {
        String lower = name.toLowerCase(Locale.ROOT);

        if (lower.endsWith(".ttf") || lower.endsWith(".otf")) {
            return new ResourceLocation(FONT_DIRECTORY + name);
        }

        for (String extension : FONT_EXTENSIONS) {
            ResourceLocation location = new ResourceLocation(FONT_DIRECTORY + name + extension);

            if (resourceExists(location)) {
                return location;
            }
        }

        return new ResourceLocation(FONT_DIRECTORY + name + FONT_EXTENSIONS[0]);
    }

    private static boolean resourceExists(ResourceLocation location) {
        try {
            IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location);
            resource.getInputStream().close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static Font getFontFromTTF(ResourceLocation fontLocation, float fontSize, int fontType) {
        try (InputStream stream = Minecraft.getMinecraft().getResourceManager().getResource(fontLocation).getInputStream()) {
            return Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont(fontSize);
        } catch (Exception e) {
            e.printStackTrace();
            return new Font(Font.DIALOG, fontType, Math.max((int) fontSize, 1));
        }
    }
}