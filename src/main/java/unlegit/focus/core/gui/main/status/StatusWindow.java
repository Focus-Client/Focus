package unlegit.focus.core.gui.main.status;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiClip;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;
import unlegit.focus.utilities.impl.render.Render2DUtils;

public final class StatusWindow {

    private static final String TITLE = "Status";
    private static final String EMPTY_TEXT = "Nothing to report";
    private static final int FONT_SIZE = 14;
    private static final int HEADER_HEIGHT = 15;
    private static final int ICON_SIZE = 16;
    private static final int PADDING = 5;
    private static final int ROW_GAP = 4;
    private static final int GRIP_SIZE = 10;
    private static final int SCROLLBAR_WIDTH = 2;
    private static final float LINE_SPACING = 1.0F;
    private static final float MIN_WIDTH = 120.0F;
    private static final float MIN_HEIGHT = 60.0F;
    private static final float SCROLL_STEP = 12.0F;
    private static final long REFRESH_INTERVAL_MILLIS = 1000L;
    private static final int COLOR_WHITE = Color.WHITE.getRGB();
    private static final int COLOR_BODY = new Color(190, 190, 190).getRGB();
    private static final int COLOR_MUTED = new Color(140, 140, 140).getRGB();
    private static final int COLOR_DEV = new Color(255, 209, 102).getRGB();
    private static final int COLOR_GRIP = 0x55FFFFFF;
    private static final int COLOR_GRIP_ACTIVE = 0xCCFFFFFF;
    private static final int COLOR_SCROLLBAR = 0x66FFFFFF;

    private enum Interaction {
        NONE, DRAG, RESIZE
    }

    private record Row(StatusEntry entry, List<String> lines, float height) {
    }

    private final float marginLeft;
    private final float marginTop;

    private float x;
    private float y;
    private float width;
    private float height;
    private float grabX;
    private float grabY;
    private float scroll;
    private boolean positioned;
    private long nextRefresh;
    private Interaction interaction = Interaction.NONE;
    private List<StatusEntry> entries = List.of();

    public StatusWindow(float width, float height, float marginLeft, float marginTop) {
        this.width = width;
        this.height = height;
        this.marginLeft = marginLeft;
        this.marginTop = marginTop;
    }

    public void draw(int mouseX, int mouseY, ScaledResolution resolution) {
        CustomFontRenderer font = FontUtils.getFont("focus", FONT_SIZE);

        if (font == null) {
            return;
        }

        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();

        placeInitially();

        if (interaction != Interaction.NONE && !Mouse.isButtonDown(0)) {
            interaction = Interaction.NONE;
        }

        applyInteraction(mouseX, mouseY, screenWidth, screenHeight);
        keepOnScreen(screenWidth, screenHeight);
        refreshEntries();

        float textX = PADDING * 2 + ICON_SIZE;
        int textWidth = Math.max(1, (int) (width - textX - PADDING - SCROLLBAR_WIDTH - 1));
        List<Row> rows = layout(font, textWidth);

        float contentHeight = PADDING;

        for (Row row : rows) {
            contentHeight += row.height() + ROW_GAP;
        }

        float viewHeight = height - HEADER_HEIGHT;
        float maxScroll = Math.max(0.0F, contentHeight - viewHeight);
        scroll = clamp(scroll, 0.0F, maxScroll);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);

        try {
            drawFrame(font);
            drawRows(font, rows, textX);
            drawScrollbar(contentHeight, viewHeight, maxScroll);
            drawGrip(inGrip(mouseX, mouseY) || interaction == Interaction.RESIZE);
        } finally {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        }
    }

    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }

        if (button != 0) {
            return true;
        }

        if (inGrip(mouseX, mouseY)) {
            interaction = Interaction.RESIZE;
            grabX = x + width - mouseX;
            grabY = y + height - mouseY;
        } else if (mouseY < y + HEADER_HEIGHT) {
            interaction = Interaction.DRAG;
            grabX = mouseX - x;
            grabY = mouseY - y;
        }

        return true;
    }

    public void mouseReleased(int button) {
        if (button == 0) {
            interaction = Interaction.NONE;
        }
    }

    public boolean mouseScrolled(int mouseX, int mouseY, int wheelDelta) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }

        scroll -= Math.signum(wheelDelta) * SCROLL_STEP;
        return true;
    }

    private void placeInitially() {
        if (positioned) {
            return;
        }

        x = marginLeft;
        y = marginTop;
        positioned = true;
    }

    private void applyInteraction(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        switch (interaction) {
            case DRAG -> {
                x = mouseX - grabX;
                y = mouseY - grabY;
            }
            case RESIZE -> {
                width = clamp(mouseX + grabX - x, MIN_WIDTH, screenWidth - x);
                height = clamp(mouseY + grabY - y, MIN_HEIGHT, screenHeight - y);
            }
            case NONE -> {
            }
        }
    }

    private void keepOnScreen(int screenWidth, int screenHeight) {
        width = clamp(width, MIN_WIDTH, screenWidth);
        height = clamp(height, MIN_HEIGHT, screenHeight);
        x = clamp(x, 0.0F, screenWidth - width);
        y = clamp(y, 0.0F, screenHeight - height);
    }

    private void refreshEntries() {
        long now = System.currentTimeMillis();

        if (now < nextRefresh) {
            return;
        }

        nextRefresh = now + REFRESH_INTERVAL_MILLIS;

        List<StatusEntry> merged = new ArrayList<>(DevMessages.active());
        merged.addAll(SeasonalMessages.upcoming(LocalDate.now()));
        entries = merged;
    }

    private List<Row> layout(CustomFontRenderer font, int textWidth) {
        float lineHeight = lineHeight(font);
        List<Row> rows = new ArrayList<>(entries.size());

        for (StatusEntry entry : entries) {
            List<String> lines = wrap(font, entry.body(), textWidth);
            rows.add(new Row(entry, lines, Math.max(ICON_SIZE, lineHeight * (lines.size() + 1))));
        }

        return rows;
    }

    private void drawFrame(CustomFontRenderer font) {
        Render2DUtils.drawCenteredGradientRect(0.0D, 0.0D, width, HEADER_HEIGHT,
                GuiAccent.accentDarker().getRGB(), GuiAccent.accentDarkest().getRGB());
        Gui.drawRect(0, HEADER_HEIGHT, (int) width, (int) height, BgColors.MAIN.getRGB());

        font.drawStringWithShadow(TITLE, (width - font.getStringWidthF(TITLE)) / 2.0F,
                (HEADER_HEIGHT - font.getHeight()) / 2.0F, COLOR_WHITE);
    }

    private void drawRows(CustomFontRenderer font, List<Row> rows, float textX) {
        GuiClip.begin(x, y + HEADER_HEIGHT, x + width, y + height);

        try {
            if (rows.isEmpty()) {
                float emptyY = HEADER_HEIGHT + (height - HEADER_HEIGHT - font.getHeight()) / 2.0F;
                font.drawStringWithShadow(EMPTY_TEXT, (width - font.getStringWidthF(EMPTY_TEXT)) / 2.0F, emptyY,
                        COLOR_MUTED);
                return;
            }

            float lineHeight = lineHeight(font);
            float rowY = HEADER_HEIGHT + PADDING - scroll;

            for (Row row : rows) {
                if (rowY + row.height() >= HEADER_HEIGHT && rowY <= height) {
                    drawItem(row.entry().icon(), PADDING, rowY);
                    font.drawStringWithShadow(row.entry().title(), textX, rowY, titleColor(row.entry()));

                    float lineY = rowY + lineHeight;

                    for (String line : row.lines()) {
                        font.drawStringWithShadow(line, textX, lineY, COLOR_BODY);
                        lineY += lineHeight;
                    }
                }

                rowY += row.height() + ROW_GAP;
            }
        } finally {
            GuiClip.end();
        }
    }

    private void drawScrollbar(float contentHeight, float viewHeight, float maxScroll) {
        if (maxScroll <= 0.0F) {
            return;
        }

        float barHeight = Math.max(8.0F, viewHeight * viewHeight / contentHeight);
        float barY = HEADER_HEIGHT + (viewHeight - barHeight) * (scroll / maxScroll);
        int barRight = (int) width - 1;

        Gui.drawRect(barRight - SCROLLBAR_WIDTH, (int) barY, barRight, (int) (barY + barHeight), COLOR_SCROLLBAR);
    }

    private void drawGrip(boolean active) {
        int color = active ? COLOR_GRIP_ACTIVE : COLOR_GRIP;
        int right = (int) width - 3;
        int bottom = (int) height - 3;

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column + row < 3; column++) {
                int dotX = right - column * 3;
                int dotY = bottom - row * 3;
                Gui.drawRect(dotX, dotY, dotX + 1, dotY + 1, color);
            }
        }
    }

    private boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    private boolean inGrip(int mouseX, int mouseY) {
        return mouseX >= x + width - GRIP_SIZE && mouseX <= x + width
                && mouseY >= y + height - GRIP_SIZE && mouseY <= y + height;
    }

    private static int titleColor(StatusEntry entry) {
        return entry.kind() == StatusEntry.Kind.DEV ? COLOR_DEV : ColorUtils.getColor().getRGB();
    }

    private static float lineHeight(CustomFontRenderer font) {
        return font.getHeight() + LINE_SPACING;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static List<String> wrap(CustomFontRenderer font, String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String word : text.split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }

            if (current.length() == 0) {
                current.append(word);
            } else if (font.getStringWidth(current + " " + word) > maxWidth) {
                lines.add(current.toString());
                current.setLength(0);
                current.append(word);
            } else {
                current.append(' ').append(word);
            }
        }

        if (current.length() > 0) {
            lines.add(current.toString());
        }

        return lines;
    }

    private static void drawItem(ItemStack stack, double x, double y) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0D);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();

        try {
            mc.getRenderItem().renderItemIntoGUI(stack, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableDepth();
            GlStateManager.enableTexture2D();
            GlStateManager.popMatrix();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}