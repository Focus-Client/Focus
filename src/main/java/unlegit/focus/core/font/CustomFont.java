package unlegit.focus.core.font;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CustomFont {

    protected static final int ATLAS_SIZE = 1024;

    private static final int PADDING = 2;
    private static final int GLYPH_PAD = 4;
    private static final int SYMBOL_START = 0x2000;

    private static final String[] FALLBACK_FONT_NAMES = {
            "Segoe UI", "Arial", "Helvetica Neue", "Helvetica", "Noto Sans", "DejaVu Sans",
            "Segoe UI Symbol", "Segoe UI Emoji", "Noto Sans Symbols", "Noto Sans Symbols 2",
            "Apple Symbols", "Symbola", "Arial Unicode MS"
    };

    protected Font font;
    protected boolean antiAlias;
    protected boolean fractionalMetrics;
    protected int fontHeight = -1;
    protected int charOffset = 0;
    protected int ascent;
    protected int capHeight;
    protected float capCenter;
    protected final float resolution;
    protected final float coordinateScale;

    private final int fallbackStyle;
    private final Glyph[][] blocks = new Glyph[256][];
    private final List<Page> pages = new ArrayList<>();
    private final List<DynamicTexture> garbage = new ArrayList<>();

    private List<Font> fallbackFonts = new ArrayList<>();
    private List<Font> renderFallbackFonts = new ArrayList<>();
    private Font renderFont;
    private Graphics2D measureGraphics;
    private FontRenderContext renderContext;
    private int cellAscent;
    private int cellHeight;
    private int symbolMaxInkHeight;

    public CustomFont(Font font, boolean antiAlias, boolean fractionalMetrics) {
        this(font, font.getStyle(), antiAlias, fractionalMetrics, 1.0F);
    }

    protected CustomFont(Font font, int fallbackStyle, boolean antiAlias, boolean fractionalMetrics) {
        this(font, fallbackStyle, antiAlias, fractionalMetrics, 1.0F);
    }

    protected CustomFont(Font font, int fallbackStyle, boolean antiAlias, boolean fractionalMetrics, float resolution) {
        this.font = font;
        this.fallbackStyle = fallbackStyle;
        this.antiAlias = antiAlias;
        this.fractionalMetrics = fractionalMetrics;
        this.resolution = Math.max(1.0F, resolution);
        this.coordinateScale = 2.0F * this.resolution;
        rebuild();
    }

    private synchronized void rebuild() {
        releasePages();
        Arrays.fill(blocks, null);

        if (measureGraphics != null) {
            measureGraphics.dispose();
        }

        measureGraphics = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        applyHints(measureGraphics);
        renderContext = measureGraphics.getFontRenderContext();
        renderFont = font.deriveFont(font.getSize2D() * resolution);
        fallbackFonts = loadFallbackFonts();
        renderFallbackFonts = new ArrayList<>();

        for (Font fallback : fallbackFonts) {
            renderFallbackFonts.add(fallback.deriveFont(fallback.getSize2D() * resolution));
        }

        FontMetrics baseMetrics = measureGraphics.getFontMetrics(font);
        int baseAscent = Math.max(baseMetrics.getMaxAscent(), 1);
        int baseCellAscent = baseAscent;
        int baseCellDescent = Math.max(baseMetrics.getMaxDescent(), 1);

        for (Font fallback : fallbackFonts) {
            FontMetrics metrics = measureGraphics.getFontMetrics(fallback);
            baseCellAscent = Math.max(baseCellAscent, metrics.getMaxAscent());
            baseCellDescent = Math.max(baseCellDescent, metrics.getMaxDescent());
        }

        ascent = Math.round(baseAscent * resolution);
        cellAscent = Math.round(baseCellAscent * resolution);
        int cellDescent = Math.round(baseCellDescent * resolution);

        FontMetrics renderMetrics = measureGraphics.getFontMetrics(renderFont);
        cellAscent = Math.max(cellAscent, renderMetrics.getMaxAscent());
        cellDescent = Math.max(cellDescent, renderMetrics.getMaxDescent());

        for (Font fallback : renderFallbackFonts) {
            FontMetrics metrics = measureGraphics.getFontMetrics(fallback);
            cellAscent = Math.max(cellAscent, metrics.getMaxAscent());
            cellDescent = Math.max(cellDescent, metrics.getMaxDescent());
        }

        cellHeight = cellAscent + cellDescent;
        fontHeight = baseMetrics.getHeight();

        Rectangle2D cap = font.createGlyphVector(renderContext, "H").getVisualBounds();

        if (cap.getHeight() > 0.0D) {
            capHeight = Math.max((int) Math.round(cap.getHeight() * resolution), 1);
            capCenter = (float) (cap.getCenterY() * resolution);
        } else {
            capHeight = Math.max((int) (ascent * 0.7D), 1);
            capCenter = -capHeight / 2.0F;
        }

        symbolMaxInkHeight = (int) (capHeight * 1.4D);
    }

    private void applyHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
                fractionalMetrics ? RenderingHints.VALUE_FRACTIONALMETRICS_ON : RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                antiAlias ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                antiAlias ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    private List<Font> loadFallbackFonts() {
        List<Font> fallbacks = new ArrayList<>();
        float size = font.getSize2D();

        for (String name : FALLBACK_FONT_NAMES) {
            Font candidate = new Font(name, fallbackStyle, 1);

            if (candidate.getFamily().equalsIgnoreCase(name)) {
                fallbacks.add(candidate.deriveFont(size));
            }
        }

        fallbacks.add(new Font(Font.DIALOG, fallbackStyle, 1).deriveFont(size));
        return fallbacks;
    }

    private void releasePages() {
        for (Page page : pages) {
            page.graphics.dispose();

            if (page.texture != null) {
                garbage.add(page.texture);
            }
        }

        pages.clear();
    }

    private void flushGarbage() {
        if (garbage.isEmpty()) {
            return;
        }

        for (DynamicTexture texture : garbage) {
            texture.deleteGlTexture();
        }

        garbage.clear();
    }

    protected Glyph getGlyph(char c) {
        Glyph[] block = blocks[c >> 8];
        Glyph glyph = block == null ? null : block[c & 0xFF];
        return glyph != null ? glyph : createGlyph(c);
    }

    private synchronized Glyph createGlyph(char c) {
        Glyph[] block = blocks[c >> 8];

        if (block == null) {
            block = new Glyph[256];
            blocks[c >> 8] = block;
        }

        Glyph existing = block[c & 0xFF];

        if (existing != null) {
            return existing;
        }

        Glyph glyph = buildGlyph(c);
        block[c & 0xFF] = glyph;
        return glyph;
    }

    private Glyph buildGlyph(char c) {
        int type = Character.getType(c);

        if (Character.isISOControl(c) || isZeroWidth(c) || type == Character.SURROGATE || type == Character.UNASSIGNED) {
            return Glyph.BLANK;
        }

        if (type == Character.PRIVATE_USE && !font.canDisplay(c)) {
            return Glyph.BLANK;
        }

        Font baseFont = resolveFont(c);

        if (baseFont == null) {
            return Glyph.VANILLA;
        }

        Font renderFont = resolveRenderFont(baseFont);
        String text = String.valueOf(c);
        float advance = (float) baseFont.getStringBounds(text, renderContext).getWidth() * resolution;
        Rectangle2D ink = renderFont.createGlyphVector(renderContext, text).getVisualBounds();

        if (ink.isEmpty()) {
            return Character.isSpaceChar(c) ? Glyph.spacing(advance) : Glyph.BLANK;
        }

        int padLeft = GLYPH_PAD + Math.max(0, (int) Math.ceil(-ink.getMinX()));
        int inkRight = (int) Math.ceil(Math.max(advance, ink.getMaxX()));
        int width = padLeft + inkRight + GLYPH_PAD;

        if (width > ATLAS_SIZE) {
            return Glyph.spacing(advance);
        }

        float offsetY = ascent - cellAscent;

        if (baseFont != font && c >= SYMBOL_START && ink.getHeight() <= symbolMaxInkHeight) {
            offsetY += Math.round(capCenter - ink.getCenterY());
        }

        int[] slot = allocate(width);
        Page page = pages.get(slot[0]);
        Graphics2D g = page.graphics;

        g.setClip(slot[1], slot[2], width, cellHeight);
        g.setFont(renderFont);
        g.drawString(text, slot[1] + padLeft, slot[2] + cellAscent);
        g.setClip(null);
        page.dirty = true;

        return new Glyph(advance, false, slot[0], slot[1], slot[2], width, cellHeight, -padLeft, offsetY);
    }

    private Font resolveFont(char c) {
        if (font.canDisplay(c)) {
            return font;
        }

        for (Font fallback : fallbackFonts) {
            if (fallback.canDisplay(c)) {
                return fallback;
            }
        }

        return null;
    }

    private Font resolveRenderFont(Font baseFont) {
        if (baseFont == font) {
            return renderFont;
        }

        for (int i = 0; i < fallbackFonts.size(); i++) {
            if (fallbackFonts.get(i) == baseFont) {
                return renderFallbackFonts.get(i);
            }
        }

        return renderFont;
    }

    private int[] allocate(int width) {
        if (pages.isEmpty()) {
            pages.add(new Page());
        }

        Page page = pages.get(pages.size() - 1);

        if (page.cursorX + width > ATLAS_SIZE) {
            page.cursorX = 0;
            page.cursorY += cellHeight + PADDING;
        }

        if (page.cursorY + cellHeight > ATLAS_SIZE) {
            page = new Page();
            pages.add(page);
        }

        int[] slot = {pages.size() - 1, page.cursorX, page.cursorY};
        page.cursorX += width + PADDING;
        return slot;
    }

    protected synchronized void bindPage(int index) {
        flushGarbage();

        Page page = pages.get(index);

        if (page.texture == null) {
            page.texture = new DynamicTexture(ATLAS_SIZE, ATLAS_SIZE);
            page.dirty = true;
        }

        int id = page.texture.getGlTextureId();

        if (!page.dirty) {
            GlStateManager.bindTexture(id);
            return;
        }

        int[] source = ((DataBufferInt) page.image.getRaster().getDataBuffer()).getData();
        System.arraycopy(source, 0, page.texture.getTextureData(), 0, source.length);
        page.texture.updateDynamicTexture();

        GlStateManager.bindTexture(id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        page.dirty = false;
    }

    protected void drawGlyph(Glyph glyph, double x, double y) {
        double left = x + glyph.offsetX;
        double top = y + glyph.offsetY;
        double right = left + glyph.width;
        double bottom = top + glyph.height;
        float u0 = glyph.atlasX / (float) ATLAS_SIZE;
        float v0 = glyph.atlasY / (float) ATLAS_SIZE;
        float u1 = (glyph.atlasX + glyph.width) / (float) ATLAS_SIZE;
        float v1 = (glyph.atlasY + glyph.height) / (float) ATLAS_SIZE;

        GL11.glTexCoord2f(u0, v0);
        GL11.glVertex2d(left, top);
        GL11.glTexCoord2f(u0, v1);
        GL11.glVertex2d(left, bottom);
        GL11.glTexCoord2f(u1, v1);
        GL11.glVertex2d(right, bottom);
        GL11.glTexCoord2f(u1, v0);
        GL11.glVertex2d(right, top);
    }

    protected float step(Glyph glyph) {
        if (glyph == Glyph.BLANK || glyph.delegate) {
            return 0.0F;
        }

        return glyph.advance + charOffset;
    }

    public int getCharOffset() {
        return charOffset;
    }

    public void setCharOffset(int charOffset) {
        this.charOffset = charOffset;
    }

    public int getStringHeight(String text) {
        return getHeight();
    }

    public int getHeight() {
        return Math.round((this.fontHeight - 8) / 2f);
    }

    public int getStringWidth(String text) {
        return (int) Math.ceil(getStringWidthF(text));
    }

    public float getStringWidthF(String text) {
        if (text == null) {
            return 0.0F;
        }

        float width = 0.0F;

        for (int i = 0; i < text.length(); i++) {
            width += step(getGlyph(text.charAt(i)));
        }

        return width / coordinateScale;
    }

    protected static boolean isZeroWidth(char c) {
        int type = Character.getType(c);
        return type == Character.FORMAT
                || type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }

    public boolean isAntiAlias() {
        return antiAlias;
    }

    public void setAntiAlias(boolean antiAlias) {
        if (this.antiAlias != antiAlias) {
            this.antiAlias = antiAlias;
            rebuild();
        }
    }

    public boolean isFractionalMetrics() {
        return fractionalMetrics;
    }

    public void setFractionalMetrics(boolean fractionalMetrics) {
        if (this.fractionalMetrics != fractionalMetrics) {
            this.fractionalMetrics = fractionalMetrics;
            rebuild();
        }
    }

    public Font getFont() {
        return font;
    }

    public void setFont(Font font) {
        this.font = font;
        rebuild();
    }

    private final class Page {
        final BufferedImage image = new BufferedImage(ATLAS_SIZE, ATLAS_SIZE, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        DynamicTexture texture;
        int cursorX;
        int cursorY;
        boolean dirty = true;

        Page() {
            applyHints(graphics);
            graphics.setColor(Color.WHITE);
        }
    }

    protected static final class Glyph {
        static final Glyph BLANK = new Glyph(0.0F, false, -1, 0, 0, 0, 0, 0.0F, 0.0F);
        static final Glyph VANILLA = new Glyph(0.0F, true, -1, 0, 0, 0, 0, 0.0F, 0.0F);

        final float advance;
        final boolean delegate;
        final int page;
        final int atlasX;
        final int atlasY;
        final int width;
        final int height;
        final float offsetX;
        final float offsetY;

        Glyph(float advance, boolean delegate, int page, int atlasX, int atlasY, int width, int height,
              float offsetX, float offsetY) {
            this.advance = advance;
            this.delegate = delegate;
            this.page = page;
            this.atlasX = atlasX;
            this.atlasY = atlasY;
            this.width = width;
            this.height = height;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }

        static Glyph spacing(float advance) {
            return new Glyph(advance, false, -1, 0, 0, 0, 0, 0.0F, 0.0F);
        }

        boolean visible() {
            return page >= 0;
        }
    }
}