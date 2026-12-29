package unlegit.focus.core.gui.click;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.BedDefenseSetting;
import unlegit.focus.modules.impl.player.BedDefenderModule;
import unlegit.focus.modules.impl.player.beddefense.BedAnchor;
import unlegit.focus.modules.impl.player.beddefense.BedDefenseBlockType;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePlacement;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePreset;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BedDefensePanel {

    private static final double PANEL_WIDTH = 300.0D;
    private static final double HEADER_HEIGHT = GuiMetrics.HEADER_HEIGHT;
    private static final double TOP_PAD = 8.0D;
    private static final double SECTION_LABEL = 12.0D;
    private static final double LABEL_GAP = 6.0D;
    private static final double ROW_HEIGHT = 16.0D;
    private static final double VISIBLE_ROWS = 10.0D;
    private static final double FOOTER_GAP = 8.0D;
    private static final double FOOTER_HEIGHT = 16.0D;
    private static final double BOTTOM_PAD = 8.0D;
    private static final double SIDE = 8.0D;
    private static final double RECORD_WIDTH = 52.0D;
    private static final double MENU_WIDTH = 62.0D;
    private static final double MENU_ITEM = 13.0D;
    private static final double PREVIEW_GAP = 6.0D;
    private static final double PREVIEW_WIDTH = 148.0D;
    private static final double PREVIEW_PREVIEW_HEIGHT = 76.0D;
    private static final double PREVIEW_HEADER = 15.0D;
    private static final double PREVIEW_INFO = 12.0D;
    private static final double PREVIEW_CELL = 18.0D;
    private static final double PREVIEW_COLUMNS = 5.0D;
    private static final double PREVIEW_HOVER_DELAY = 300L;
    private static final double DIALOG_WIDTH = 220.0D;
    private static final double DIALOG_HEIGHT = 80.0D;
    private static final long ROTATION_CYCLE = 16000L;

    private static final Color ROW_BASE = new Color(45, 45, 45);
    private static final Color ROW_MUTED = new Color(0x999999);
    private static final Color ROW_DIM = new Color(0x777777);
    private static final Color ROW_BORDER = new Color(0x3A3A3A);
    private static final Color CHECK_OFF = new Color(65, 65, 69);
    private static final Color CELL_BG = new Color(45, 45, 49);
    private static final Color DANGER = new Color(0xE95050);

    private enum DialogType {
        RECORD, RENAME, DELETE
    }

    private record BlockCount(BedDefenseBlockType type, int blockId, int count) {
    }

    private BedDefenseSetting setting;
    private boolean open;
    private double openAnim;
    private double panelX = -1.0D;
    private double panelY = -1.0D;
    private int screenWidth;
    private int screenHeight;
    private boolean draggingPanel;
    private double grabX;
    private double grabY;
    private double scroll;

    private UUID pressedId;
    private double dragStartY;
    private boolean draggingRow;
    private UUID menuId;
    private BedDefensePreset hovered;
    private double hoveredRowTop;
    private UUID hoverShownId;
    private long hoverStart;
    private BedDefensePreset previewPreset;
    private long previewStart;

    private DialogType dialogType;
    private UUID dialogTarget;
    private final StringBuilder dialogText = new StringBuilder();

    private static BedDefenseSetting requested;

    public static void request(BedDefenseSetting setting) {
        requested = setting;
    }

    private void takePanelRequest() {
        if (requested != null) {
            open(requested);
            requested = null;
        }
    }

    public void open(BedDefenseSetting setting) {
        this.setting = setting;
        this.open = true;
        resetInteraction();
        this.scroll = 0.0D;
    }

    public void close() {
        this.open = false;
        resetInteraction();
    }

    private void resetInteraction() {
        this.draggingPanel = false;
        this.pressedId = null;
        this.draggingRow = false;
        this.menuId = null;
        this.dialogType = null;
        this.dialogTarget = null;
        this.dialogText.setLength(0);
        this.hovered = null;
        this.hoverShownId = null;
        this.previewPreset = null;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean isMouseOver(int mouseX, int mouseY) {
        return setting != null && openAnim >= GuiMetrics.MIN_ALPHA
                && hovered(mouseX, mouseY, panelX, PANEL_WIDTH, panelY, panelHeight());
    }

    public void tick(int screenWidth, int screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        takePanelRequest();
        openAnim = GuiMetrics.approach(openAnim, open ? 1.0D : 0.0D, GuiMetrics.EXPAND_SPEED);
        if (!open && openAnim < 0.005D) {
            return;
        }
        if (panelX < 0.0D || panelY < 0.0D) {
            panelX = (screenWidth - PANEL_WIDTH) / 2.0D + 90.0D;
            panelY = 60.0D;
        }
        clampToScreen();
    }

    public void draw(int mouseX, int mouseY, double alpha) {
        if (draggingPanel && open) {
            panelX = mouseX - grabX;
            panelY = mouseY - grabY;
            clampToScreen();
        }
        if (setting == null || openAnim < GuiMetrics.MIN_ALPHA) {
            return;
        }
        alpha *= openAnim;
        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }
        boolean clipped = openAnim < 0.999D;
        if (clipped) {
            GuiDraw.pushClip(panelX, panelY, panelX + PANEL_WIDTH, panelY + revealedHeight());
        }
        try {
            drawPanel(mouseX, mouseY, alpha);
        } finally {
            if (clipped) {
                GuiDraw.popClip();
            }
        }
        drawMenu(mouseX, mouseY, alpha);
        drawPreview(mouseX, mouseY, alpha);
        drawDialog(mouseX, mouseY, alpha);
    }

    private void drawPanel(int mouseX, int mouseY, double alpha) {
        CustomFontRenderer font = GuiDraw.font();
        CustomFontRenderer rowFont = GuiDraw.rowFont();
        int accent = GuiAccent.accentRgb();
        int textColor = GuiDraw.fade(Color.WHITE.getRGB(), alpha);
        double panelBottom = panelY + panelHeight();
        List<BedDefensePreset> presets = setting.getValue();

        Render2DUtils.drawCenteredGradientRect(panelX, panelY, panelX + PANEL_WIDTH, panelY + HEADER_HEIGHT,
                GuiDraw.fade(GuiAccent.accentDarker().getRGB(), alpha),
                GuiDraw.fade(GuiAccent.accentDarkest().getRGB(), alpha));
        GuiDraw.fill(panelX, panelY + HEADER_HEIGHT, panelX + PANEL_WIDTH, panelBottom,
                GuiDraw.fade(BgColors.MAIN_FULL_ALPHA.getRGB(), alpha * 0.8D));

        String title = "Bed Defender";
        double titleY = GuiDraw.textY(font, panelY, HEADER_HEIGHT);
        font.drawStringWithShadow(title, (float) GuiDraw.leftX(panelX), (float) titleY, textColor);
        font.drawStringWithShadow("X", (float) (panelX + PANEL_WIDTH - 14.0D), (float) titleY, textColor);

        drawCaption(rowFont, "Defenses", panelY + HEADER_HEIGHT + TOP_PAD, alpha);

        this.hovered = null;
        this.hoveredRowTop = 0.0D;
        double listTop = listTop();
        double listHeight = listHeight();
        double left = panelX + SIDE;
        double right = panelX + PANEL_WIDTH - SIDE;
        if (presets.isEmpty()) {
            double y = GuiDraw.textY(rowFont, listTop, ROW_HEIGHT);
            rowFont.drawStringWithShadow("No defenses", (float) left + 4.0F, (float) y,
                    GuiDraw.fade(ROW_DIM.getRGB(), alpha));
        }
        boolean mouseInList = open && dialogType == null
                && hovered(mouseX, mouseY, left, right - left, listTop, listHeight);
        GuiDraw.pushClip(left, listTop, right, listTop + listHeight);
        try {
            int first = Math.max(0, (int) Math.floor(scroll / ROW_HEIGHT));
            for (int i = first; i < presets.size(); i++) {
                double rowTop = listTop + i * ROW_HEIGHT - scroll;
                if (rowTop >= listTop + listHeight) {
                    break;
                }
                if (rowTop + ROW_HEIGHT <= listTop) {
                    continue;
                }
                BedDefensePreset preset = presets.get(i);
                boolean over = mouseInList && mouseY >= rowTop && mouseY < rowTop + ROW_HEIGHT;
                boolean pressed = pressedId != null && pressedId.equals(preset.id);
                if (over) {
                    this.hovered = preset;
                    this.hoveredRowTop = rowTop;
                }
                double boxLeft = left + 3.0D;
                double boxTop = rowTop + (ROW_HEIGHT - 6.5D) / 2.0D;
                GuiDraw.fill(boxLeft - 0.5D, boxTop - 0.5D, boxLeft + 6.5D, boxTop + 6.5D,
                        GuiDraw.fade(0x0F0F13, alpha * 0.8D));
                int box = preset.enabled ? accent : CHECK_OFF.getRGB();
                GuiDraw.fill(boxLeft, boxTop, boxLeft + 6.0D, boxTop + 6.0D, GuiDraw.fade(box, alpha));

                boolean showMenu = preset.builtinId == null && (over || preset.id.equals(menuId));
                double rightPad = showMenu ? 14.0D : 4.0D;
                double nameX = left + 13.0D;
                String name = GuiDraw.trim(rowFont, preset.name, Math.max(0.0D, right - nameX - rightPad));
                double nameY = GuiDraw.textY(rowFont, rowTop, ROW_HEIGHT);
                int nameColor = pressed ? accent : (preset.enabled ? Color.WHITE.getRGB() : ROW_MUTED.getRGB());
                rowFont.drawStringWithShadow(name, (float) nameX, (float) nameY, GuiDraw.fade(nameColor, alpha));
                if (showMenu) {
                    boolean menuHover = over && mouseX >= right - 14.0D;
                    rowFont.drawStringWithShadow("...", (float) (right - 11.0D), (float) nameY,
                            GuiDraw.fade(menuHover || preset.id.equals(menuId) ? accent : ROW_DIM.getRGB(), alpha));
                }
            }
        } finally {
            GuiDraw.popClip();
        }
        drawFooter(rowFont, accent, alpha, mouseX, mouseY);
    }

    private void drawFooter(CustomFontRenderer font, int accent, double alpha, int mouseX, int mouseY) {
        double y = footerY();
        double textY = GuiDraw.textY(font, y, FOOTER_HEIGHT);
        String hint = GuiDraw.trim(font, "Drag to reorder & hover over selection to preview",
                PANEL_WIDTH - SIDE * 2.0D - RECORD_WIDTH - 6.0D);
        font.drawStringWithShadow(hint, (float) (panelX + SIDE), (float) textY,
                GuiDraw.fade(ROW_DIM.getRGB(), alpha));
        double x = recordX();
        boolean over = dialogType == null && hovered(mouseX, mouseY, x, RECORD_WIDTH, y, FOOTER_HEIGHT);
        int base = ROW_BASE.getRGB();
        int bg = over ? GuiDraw.mix(base, accent, 0.45D) : base;
        GuiDraw.fill(x, y, x + RECORD_WIDTH, y + FOOTER_HEIGHT, GuiDraw.fade(bg, alpha));
        outline(x, y, x + RECORD_WIDTH, y + FOOTER_HEIGHT,
                GuiDraw.fade(over ? accent : ROW_BORDER.getRGB(), alpha));
        String label = "+ Record";
        font.drawStringWithShadow(label,
                (float) GuiDraw.centerX(x, RECORD_WIDTH, font.getStringWidthF(label)), (float) textY,
                GuiDraw.fade(over ? Color.WHITE.getRGB() : ROW_MUTED.getRGB(), alpha));
    }

    private void drawMenu(int mouseX, int mouseY, double alpha) {
        if (menuId == null || setting == null) {
            return;
        }
        int index = indexOf(menuId);
        if (index < 0) {
            menuId = null;
            return;
        }
        double x = menuX();
        double y = menuY(index);
        int accent = GuiAccent.accentRgb();
        GuiDraw.fill(x, y, x + MENU_WIDTH, y + MENU_ITEM * 2.0D,
                GuiDraw.fade(BgColors.MAIN_FULL_ALPHA.getRGB(), alpha * 0.95D));
        outline(x, y, x + MENU_WIDTH, y + MENU_ITEM * 2.0D, GuiDraw.fade(accent, alpha));
        CustomFontRenderer font = GuiDraw.rowFont();
        String[] labels = {"Rename", "Delete"};
        for (int i = 0; i < labels.length; i++) {
            double top = y + i * MENU_ITEM;
            boolean over = hovered(mouseX, mouseY, x, MENU_WIDTH, top, MENU_ITEM);
            if (over) {
                GuiDraw.fill(x + 1.0D, top + 0.5D, x + MENU_WIDTH - 1.0D, top + MENU_ITEM - 0.5D,
                        GuiDraw.fade(GuiDraw.mix(ROW_BASE.getRGB(), accent, 0.35D), alpha * 0.9D));
            }
            int color = i == 1 ? (over ? Color.WHITE.getRGB() : DANGER.getRGB())
                    : (over ? Color.WHITE.getRGB() : GuiDraw.TEXT_BRIGHT.getRGB());
            font.drawStringWithShadow(labels[i], (float) (x + 4.0D), (float) GuiDraw.textY(font, top, MENU_ITEM),
                    GuiDraw.fade(color, alpha));
        }
    }

    private void drawPreview(int mouseX, int mouseY, double alpha) {
        BedDefensePreset preset = hovered;
        boolean canShow = preset != null && pressedId == null && menuId == null
                && dialogType == null && !draggingPanel;
        if (!canShow) {
            hoverShownId = null;
            previewPreset = null;
            return;
        }
        long now = System.currentTimeMillis();
        if (!preset.id.equals(hoverShownId)) {
            hoverShownId = preset.id;
            hoverStart = now;
            previewPreset = null;
        }
        if (previewPreset == null) {
            if (now - hoverStart < PREVIEW_HOVER_DELAY) {
                return;
            }
            previewPreset = preset;
            previewStart = now;
        }
        if (!previewPreset.id.equals(preset.id)) {
            previewPreset = preset;
            previewStart = now;
        }
        renderPreview(previewPreset, alpha);
    }

    private void renderPreview(BedDefensePreset preset, double alpha) {
        List<BlockCount> kinds = blockCounts(preset);
        int rows = Math.max(1, (kinds.size() + 4) / 5);
        double w = PREVIEW_WIDTH;
        double h = PREVIEW_HEADER + PREVIEW_PREVIEW_HEIGHT + PREVIEW_INFO + rows * PREVIEW_CELL + 2.0D;
        double x = panelX + PANEL_WIDTH + PREVIEW_GAP;
        if (x + w > screenWidth - 2.0D) {
            x = panelX - PREVIEW_GAP - w;
        }
        x = Math.max(2.0D, x);
        double y = hoveredRowTop - 6.0D;
        if (y + h > screenHeight - 2.0D) {
            y = screenHeight - 2.0D - h;
        }
        y = Math.max(2.0D, y);
        long elapsed = Math.max(0L, System.currentTimeMillis() - previewStart);
        float rotation = ((float) (elapsed % ROTATION_CYCLE) * 360.0F) / (float) ROTATION_CYCLE + 35.0F;
        int accent = GuiAccent.accentRgb();
        CustomFontRenderer rowFont = GuiDraw.rowFont();

        GuiDraw.fill(x, y, x + w, y + h, GuiDraw.fade(BgColors.MAIN_FULL_ALPHA.getRGB(), alpha * 0.85D));
        Render2DUtils.drawCenteredGradientRect(x, y, x + w, y + PREVIEW_HEADER,
                GuiDraw.fade(GuiAccent.accentDarker().getRGB(), alpha),
                GuiDraw.fade(GuiAccent.accentDarkest().getRGB(), alpha));
        double previewTop = y + PREVIEW_HEADER;
        GuiDraw.fill(x + 1.0D, previewTop, x + w - 1.0D, previewTop + PREVIEW_PREVIEW_HEIGHT,
                GuiDraw.fade(0x111114, alpha * 0.7D));
        double infoTop = previewTop + PREVIEW_PREVIEW_HEIGHT;
        GuiDraw.fill(x + 1.0D, infoTop, x + w - 1.0D, infoTop + PREVIEW_INFO,
                GuiDraw.fade(0x232327, alpha * 0.6D));

        BedPreviewRenderer.render(preset, elapsed, rotation, x + 1.0D, previewTop, w - 2.0D, PREVIEW_PREVIEW_HEIGHT);

        String state = preset.enabled ? "Enabled" : "Disabled";
        double headerTextY = GuiDraw.textY(rowFont, y, PREVIEW_HEADER);
        int stateColor = preset.enabled ? 0x96D7B4 : 0xDC6969;
        double stateX = x + w - 4.0D - rowFont.getStringWidthF(state);
        rowFont.drawStringWithShadow(state, (float) stateX, (float) headerTextY, GuiDraw.fade(stateColor, alpha));
        String name = GuiDraw.trim(rowFont, preset.name, Math.max(0.0D, stateX - x - 8.0D));
        rowFont.drawStringWithShadow(name, (float) (x + 4.0D), (float) headerTextY,
                GuiDraw.fade(Color.WHITE.getRGB(), alpha));

        int infoColor = 0xB4B4B9;
        double infoY = GuiDraw.textY(rowFont, infoTop, PREVIEW_INFO);
        String priority = "Priority #" + (indexOf(preset.id) + 1);
        String blocks = preset.placements.size() + " blocks";
        BedDefenseBounds bounds = BedDefenseBounds.of(preset);
        String dims = (int) (bounds.maxX - bounds.minX) + "x" + (int) (bounds.maxY - bounds.minY)
                + "x" + (int) (bounds.maxZ - bounds.minZ);
        rowFont.drawStringWithShadow(priority, (float) (x + 4.0D), (float) infoY, GuiDraw.fade(infoColor, alpha));
        rowFont.drawStringWithShadow(blocks, (float) GuiDraw.centerX(x, w, rowFont.getStringWidthF(blocks)),
                (float) infoY, GuiDraw.fade(infoColor, alpha));
        rowFont.drawStringWithShadow(dims, (float) (x + w - 4.0D - rowFont.getStringWidthF(dims)),
                (float) infoY, GuiDraw.fade(infoColor, alpha));

        double gridTop = infoTop + PREVIEW_INFO;
        int cellColor = CELL_BG.getRGB();
        for (int i = 0; i < kinds.size(); i++) {
            double cellX = x + 1.0D + (i % 5) * PREVIEW_CELL;
            double cellY = gridTop + (i / 5) * PREVIEW_CELL;
            GuiDraw.fill(cellX, cellY, cellX + PREVIEW_CELL, cellY + PREVIEW_CELL,
                    GuiDraw.fade(cellColor, alpha * 0.5D));
        }
        for (int i = 0; i < kinds.size(); i++) {
            BlockCount kind = kinds.get(i);
            double cellX = x + 1.0D + (i % 5) * PREVIEW_CELL;
            double cellY = gridTop + (i / 5) * PREVIEW_CELL;
            drawItem(iconFor(kind), cellX + 1.0D, cellY + 1.0D);
            String count = kind.count() + "x";
            rowFont.drawStringWithShadow(count,
                    (float) (cellX + PREVIEW_CELL - 1.0D - rowFont.getStringWidthF(count)),
                    (float) (cellY + PREVIEW_CELL - 1.0D - rowFont.getHeight()), GuiDraw.fade(0xEBEBEB, alpha));
        }
        outline(x, y, x + w, y + h, GuiDraw.fade(accent, alpha * 0.6D));
    }

    private void drawDialog(int mouseX, int mouseY, double alpha) {
        if (dialogType == null) {
            return;
        }
        GuiDraw.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + panelHeight(),
                GuiDraw.fade(0x000000, alpha * 0.45D));
        double x = panelX + (PANEL_WIDTH - DIALOG_WIDTH) / 2.0D;
        double y = panelY + Math.max(18.0D, (panelHeight() - DIALOG_HEIGHT) / 2.0D);
        int accent = GuiAccent.accentRgb();
        CustomFontRenderer rowFont = GuiDraw.rowFont();
        GuiDraw.fill(x, y, x + DIALOG_WIDTH, y + DIALOG_HEIGHT,
                GuiDraw.fade(BgColors.MAIN_FULL_ALPHA.getRGB(), alpha));
        Render2DUtils.drawCenteredGradientRect(x, y, x + DIALOG_WIDTH, y + HEADER_HEIGHT,
                GuiDraw.fade(GuiAccent.accentDarker().getRGB(), alpha),
                GuiDraw.fade(GuiAccent.accentDarkest().getRGB(), alpha));
        String title;
        String message;
        String confirmLabel;
        if (dialogType == DialogType.RECORD) {
            title = "Record defense";
            message = "Name the preset you want to record.";
            confirmLabel = "Record";
        } else if (dialogType == DialogType.RENAME) {
            title = "Rename preset";
            message = "Enter a new name for this preset.";
            confirmLabel = "Rename";
        } else {
            title = "Delete preset?";
            message = "This custom preset will be removed.";
            confirmLabel = "Delete";
        }
        rowFont.drawStringWithShadow(title, (float) (x + 4.0D),
                (float) GuiDraw.textY(rowFont, y, HEADER_HEIGHT), GuiDraw.fade(Color.WHITE.getRGB(), alpha));
        rowFont.drawStringWithShadow(message, (float) (x + 6.0D), (float) (y + 20.0D),
                GuiDraw.fade(ROW_MUTED.getRGB(), alpha));

        if (dialogType != DialogType.DELETE) {
            double fieldX = x + 8.0D;
            double fieldY = y + 33.0D;
            double fieldW = DIALOG_WIDTH - 16.0D;
            double fieldH = 14.0D;
            GuiDraw.fill(fieldX, fieldY, fieldX + fieldW, fieldY + fieldH,
                    GuiDraw.fade(GuiDraw.BOX_BG.getRGB(), alpha));
            outline(fieldX, fieldY, fieldX + fieldW, fieldY + fieldH, GuiDraw.fade(accent, alpha * 0.7D));
            String text = dialogText.toString();
            String shown = GuiDraw.trim(rowFont, text, fieldW - 8.0D);
            double fieldTextY = GuiDraw.textY(rowFont, fieldY, fieldH);
            rowFont.drawStringWithShadow(shown, (float) (fieldX + 4.0D), (float) fieldTextY,
                    GuiDraw.fade(Color.WHITE.getRGB(), alpha));
            if ((System.currentTimeMillis() / 400L) % 2L == 0L) {
                double caretX = Math.min(fieldX + fieldW - 4.0D, fieldX + 4.0D + rowFont.getStringWidthF(shown));
                GuiDraw.fill(caretX, fieldY + 3.0D, caretX + 1.0D, fieldY + fieldH - 3.0D,
                        GuiDraw.fade(Color.WHITE.getRGB(), alpha * 0.8D));
            }
        }

        double buttonY = y + DIALOG_HEIGHT - 21.0D;
        double buttonW = 60.0D;
        double buttonH = 14.0D;
        boolean confirmOver = hovered(mouseX, mouseY, x + 8.0D, buttonW, buttonY, buttonH);
        boolean cancelOver = hovered(mouseX, mouseY, x + DIALOG_WIDTH - 8.0D - buttonW, buttonW, buttonY, buttonH);
        int base = ROW_BASE.getRGB();
        int confirmBg = confirmOver ? GuiDraw.mix(base, dialogType == DialogType.DELETE ? DANGER.getRGB() : accent, 0.45D) : base;
        GuiDraw.fill(x + 8.0D, buttonY, x + 8.0D + buttonW, buttonY + buttonH, GuiDraw.fade(confirmBg, alpha));
        outline(x + 8.0D, buttonY, x + 8.0D + buttonW, buttonY + buttonH,
                GuiDraw.fade(confirmOver ? accent : ROW_BORDER.getRGB(), alpha));
        rowFont.drawStringWithShadow(confirmLabel,
                (float) GuiDraw.centerX(x + 8.0D, buttonW, rowFont.getStringWidthF(confirmLabel)),
                (float) GuiDraw.textY(rowFont, buttonY, buttonH),
                GuiDraw.fade(confirmOver ? Color.WHITE.getRGB() : ROW_MUTED.getRGB(), alpha));
        double cancelX = x + DIALOG_WIDTH - 8.0D - buttonW;
        int cancelBg = cancelOver ? GuiDraw.mix(base, accent, 0.45D) : base;
        GuiDraw.fill(cancelX, buttonY, cancelX + buttonW, buttonY + buttonH, GuiDraw.fade(cancelBg, alpha));
        outline(cancelX, buttonY, cancelX + buttonW, buttonY + buttonH,
                GuiDraw.fade(cancelOver ? accent : ROW_BORDER.getRGB(), alpha));
        rowFont.drawStringWithShadow("Cancel",
                (float) GuiDraw.centerX(cancelX, buttonW, rowFont.getStringWidthF("Cancel")),
                (float) GuiDraw.textY(rowFont, buttonY, buttonH),
                GuiDraw.fade(cancelOver ? Color.WHITE.getRGB() : ROW_MUTED.getRGB(), alpha));
    }

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!open || setting == null) {
            return false;
        }
        boolean inside = hovered(mouseX, mouseY, panelX, PANEL_WIDTH, panelY, panelHeight());
        if (!inside) {
            if (dialogType != null) {
                return true;
            }
            if (menuId != null) {
                menuId = null;
                return true;
            }
            return false;
        }
        if (dialogType != null) {
            handleDialogClick(mouseX, mouseY);
            return true;
        }
        if (menuId != null) {
            int index = indexOf(menuId);
            if (index >= 0) {
                double x = menuX();
                double y = menuY(index);
                if (hovered(mouseX, mouseY, x, MENU_WIDTH, y, MENU_ITEM)) {
                    BedDefensePreset preset = setting.getValue().get(index);
                    menuId = null;
                    openDialog(DialogType.RENAME, preset);
                    return true;
                }
                if (hovered(mouseX, mouseY, x, MENU_WIDTH, y + MENU_ITEM, MENU_ITEM)) {
                    BedDefensePreset preset = setting.getValue().get(index);
                    menuId = null;
                    openDialog(DialogType.DELETE, preset);
                    return true;
                }
            }
            menuId = null;
        }
        if (mouseButton != 0) {
            return true;
        }
        if (hovered(mouseX, mouseY, panelX + PANEL_WIDTH - 18.0D, 18.0D, panelY, HEADER_HEIGHT)) {
            close();
            return true;
        }
        if (hovered(mouseX, mouseY, panelX, PANEL_WIDTH, panelY, HEADER_HEIGHT)) {
            draggingPanel = true;
            grabX = mouseX - panelX;
            grabY = mouseY - panelY;
            return true;
        }
        if (hovered(mouseX, mouseY, recordX(), RECORD_WIDTH, footerY(), FOOTER_HEIGHT)) {
            startRecordingFlow();
            return true;
        }
        int index = rowIndexAt(mouseY, true);
        if (index < 0 || index >= setting.getValue().size()) {
            return true;
        }
        BedDefensePreset preset = setting.getValue().get(index);
        double right = panelX + PANEL_WIDTH - SIDE;
        if (preset.builtinId == null && mouseX >= right - 14.0D) {
            menuId = preset.id.equals(menuId) ? null : preset.id;
            return true;
        }
        double left = panelX + SIDE;
        if (mouseX >= left && mouseX <= left + 11.0D) {
            setting.toggle(preset.id);
            return true;
        }
        pressedId = preset.id;
        dragStartY = mouseY;
        draggingRow = false;
        return true;
    }

    public void mouseReleased(int mouseX, int mouseY) {
        if (!open || setting == null) {
            return;
        }
        draggingPanel = false;
        if (pressedId == null) {
            return;
        }
        if (!draggingRow && Math.abs(mouseY - dragStartY) >= ROW_HEIGHT * 0.5D) {
            draggingRow = true;
        }
        if (draggingRow) {
            int oldIndex = indexOf(pressedId);
            int newIndex = rowIndexAt(mouseY, false);
            if (oldIndex >= 0 && newIndex >= 0 && newIndex < setting.getValue().size()) {
                setting.move(oldIndex, newIndex);
            }
        } else {
            setting.toggle(pressedId);
        }
        pressedId = null;
        draggingRow = false;
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        if (!open) {
            return false;
        }
        if (dialogType != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                dialogType = null;
                dialogTarget = null;
            } else if (keyCode == Keyboard.KEY_RETURN) {
                confirmDialog();
            } else if (keyCode == Keyboard.KEY_BACK) {
                if (dialogText.length() > 0) {
                    dialogText.deleteCharAt(dialogText.length() - 1);
                }
            } else if (typedChar >= 32 && typedChar != 127 && dialogText.length() < 32) {
                dialogText.append(typedChar);
            }
            return true;
        }
        if (menuId != null && keyCode == Keyboard.KEY_ESCAPE) {
            menuId = null;
            return true;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(int mouseX, int mouseY, int wheel) {
        if (!open || setting == null || wheel == 0) {
            return false;
        }
        double left = panelX + SIDE;
        double right = panelX + PANEL_WIDTH - SIDE;
        if (!hovered(mouseX, mouseY, left, right - left, listTop(), listHeight())) {
            return false;
        }
        double max = maxScroll();
        scroll = GuiMetrics.clamp(scroll - Math.signum(wheel) * ROW_HEIGHT * 2.0D, 0.0D, max);
        return true;
    }

    private void handleDialogClick(int mouseX, int mouseY) {
        double x = panelX + (PANEL_WIDTH - DIALOG_WIDTH) / 2.0D;
        double y = panelY + Math.max(18.0D, (panelHeight() - DIALOG_HEIGHT) / 2.0D);
        double buttonY = y + DIALOG_HEIGHT - 21.0D;
        double buttonW = 60.0D;
        double buttonH = 14.0D;
        if (hovered(mouseX, mouseY, x + 8.0D, buttonW, buttonY, buttonH)) {
            confirmDialog();
        } else if (hovered(mouseX, mouseY, x + DIALOG_WIDTH - 8.0D - buttonW, buttonW, buttonY, buttonH)) {
            dialogType = null;
            dialogTarget = null;
        }
    }

    private void openDialog(DialogType type, BedDefensePreset preset) {
        dialogType = type;
        dialogTarget = preset == null ? null : preset.id;
        dialogText.setLength(0);
        if (type == DialogType.RENAME && preset != null) {
            dialogText.append(preset.name);
        }
        pressedId = null;
        draggingRow = false;
    }

    private void startRecordingFlow() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) {
            NotificationComponent.pop("Bed Defense", "Join a world before recording a defense.");
            return;
        }
        if (BedAnchor.findNearbyBed(mc.thePlayer.getPositionVector()) == null) {
            NotificationComponent.pop("Bed Defense", "You need to be close to a bed.");
            return;
        }
        openDialog(DialogType.RECORD, null);
    }

    private void confirmDialog() {
        if (dialogType == DialogType.RECORD) {
            String name = dialogText.toString().trim();
            if (!setting.isNameAvailable(name, null)) {
                return;
            }
            dialogType = null;
            close();
            Minecraft.getMinecraft().displayGuiScreen(null);
            BedDefenderModule.recorder.begin(name);
        } else if (dialogType == DialogType.RENAME) {
            if (dialogTarget != null) {
                String name = dialogText.toString().trim();
                if (!setting.isNameAvailable(name, dialogTarget)) {
                    return;
                }
                setting.rename(dialogTarget, name);
            }
            dialogType = null;
            dialogTarget = null;
        } else if (dialogType == DialogType.DELETE) {
            if (dialogTarget != null) {
                setting.delete(dialogTarget);
            }
            dialogType = null;
            dialogTarget = null;
        }
    }

    private int indexOf(UUID id) {
        if (id == null || setting == null) {
            return -1;
        }
        List<BedDefensePreset> presets = setting.getValue();
        for (int i = 0; i < presets.size(); i++) {
            if (presets.get(i).id.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private List<BlockCount> blockCounts(BedDefensePreset preset) {
        Map<Long, BlockCount> counts = new LinkedHashMap<>();
        for (BedDefensePlacement placement : preset.placements) {
            long key = ((long) placement.type.ordinal() << 20)
                    | (placement.type == BedDefenseBlockType.OTHER ? placement.blockId : 0);
            BlockCount previous = counts.get(key);
            counts.put(key, new BlockCount(placement.type, placement.blockId,
                    previous == null ? 1 : previous.count() + 1));
        }
        return new ArrayList<>(counts.values());
    }

    private ItemStack iconFor(BlockCount kind) {
        Block block = BedPreviewRenderer.blockFor(kind.type(), kind.blockId());
        Item item = Item.getItemFromBlock(block);
        if (item != null) {
            return new ItemStack(item);
        }
        return new ItemStack(Item.getItemFromBlock(Blocks.anvil), 1, 100);
    }

    private void drawItem(ItemStack stack, double x, double y) {
        if (stack == null) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0D);
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();
        try {
            Minecraft.getMinecraft().getRenderItem().renderItemIntoGUI(stack, 0, 0);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableDepth();
            GlStateManager.disableTexture2D();
            GlStateManager.popMatrix();
        }
    }

    private int rowIndexAt(double mouseY, boolean limited) {
        double top = listTop();
        double bottom = top + listHeight();
        if (mouseY < top || mouseY >= bottom) {
            if (limited || setting == null || setting.getValue().isEmpty()) {
                return -1;
            }
            return mouseY < top ? 0 : setting.getValue().size() - 1;
        }
        int index = (int) Math.floor((mouseY - top + scroll) / ROW_HEIGHT);
        if (setting == null || index < 0 || index >= setting.getValue().size()) {
            return -1;
        }
        return index;
    }

    private void drawCaption(CustomFontRenderer font, String text, double y, double alpha) {
        double left = panelX + SIDE;
        float width = font.getStringWidthF(text);
        font.drawStringWithShadow(text, (float) left, (float) y, GuiDraw.fade(Color.WHITE.getRGB(), alpha));
        double lineY = y + font.getHeight() / 2.0D;
        GuiDraw.fill(left + width + 6.0D, lineY, panelX + PANEL_WIDTH - SIDE, lineY + 1.0D,
                GuiDraw.fade(Color.WHITE.getRGB(), alpha * 0.12D));
    }

    private void outline(double left, double top, double right, double bottom, int color) {
        GuiDraw.fill(left, top, right, top + 1.0D, color);
        GuiDraw.fill(left, bottom - 1.0D, right, bottom, color);
        GuiDraw.fill(left, top + 1.0D, left + 1.0D, bottom - 1.0D, color);
        GuiDraw.fill(right - 1.0D, top + 1.0D, right, bottom - 1.0D, color);
    }

    private double listTop() {
        return panelY + HEADER_HEIGHT + TOP_PAD + SECTION_LABEL + LABEL_GAP;
    }

    private double listHeight() {
        int rows = setting == null ? 0 : setting.getValue().size();
        return Math.max(1, Math.min(rows, (int) VISIBLE_ROWS)) * ROW_HEIGHT;
    }

    private double maxScroll() {
        if (setting == null) {
            return 0.0D;
        }
        return Math.max(0.0D, setting.getValue().size() * ROW_HEIGHT - listHeight());
    }

    private double footerY() {
        return listTop() + listHeight() + FOOTER_GAP;
    }

    private double recordX() {
        return panelX + PANEL_WIDTH - SIDE - RECORD_WIDTH;
    }

    private double menuX() {
        return panelX + PANEL_WIDTH - SIDE - MENU_WIDTH;
    }

    private double menuY(int index) {
        return listTop() + index * ROW_HEIGHT - scroll + ROW_HEIGHT;
    }

    private double revealedHeight() {
        return HEADER_HEIGHT + (panelHeight() - HEADER_HEIGHT) * GuiMetrics.clamp01(openAnim);
    }

    private double panelHeight() {
        return HEADER_HEIGHT + TOP_PAD + SECTION_LABEL + LABEL_GAP + listHeight()
                + FOOTER_GAP + FOOTER_HEIGHT + BOTTOM_PAD;
    }

    private void clampToScreen() {
        scroll = GuiMetrics.clamp(scroll, 0.0D, maxScroll());
        panelX = GuiMetrics.clamp(panelX, 0.0D, Math.max(0.0D, screenWidth - PANEL_WIDTH));
        panelY = GuiMetrics.clamp(panelY, 0.0D, Math.max(0.0D, screenHeight - panelHeight()));
    }

    private boolean hovered(int mouseX, int mouseY, double left, double width, double top, double height) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= top + height;
    }
}
