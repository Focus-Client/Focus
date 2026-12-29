package unlegit.focus.core.gui.click;

import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.settings.impl.HotbarLayoutSetting;
import unlegit.focus.modules.impl.player.ManagerModule;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.*;

public final class HotbarLayoutPanel {

    private static final ManagerModule.ItemType[] TYPES = ManagerModule.ItemType.values();

    private static final double PANEL_WIDTH = 340.0D;
    private static final double HEADER_HEIGHT = GuiMetrics.HEADER_HEIGHT;
    private static final double ITEM_CELL = 48.0D;
    private static final double SLOT_CELL = 34.0D;
    private static final double CELL_INSET = 2.0D;
    private static final int ITEM_COLUMNS = 6;
    private static final double ITEM_ICON_SCALE = 1.5D;
    private static final double SIDE = 26.0D;
    private static final double TOP_PAD = 10.0D;
    private static final double SECTION_GAP = 12.0D;
    private static final double SECTION_LABEL = 12.0D;
    private static final double LABEL_GAP = 6.0D;
    private static final double FOOTER_GAP = 10.0D;
    private static final double FOOTER_HEIGHT = 18.0D;
    private static final double BOTTOM_PAD = 8.0D;
    private static final double CLEAR_WIDTH = 44.0D;
    private static final double CLEAR_BUTTON_WIDTH = CLEAR_WIDTH + 12.0D;
    private static final double MIN_ITEM_ALPHA = 0.05D;

    private static final Color HOTBAR_BASE = new Color(45, 45, 45);
    private static final Color HOTBAR_HOVER = new Color(0x888888);
    private static final Color HOTBAR_MUTED = new Color(0x999999);
    private static final Color HOTBAR_DIM = new Color(0x777777);
    private static final Color HOTBAR_BORDER = new Color(0x3A3A3A);
    private static final Color STRIP = new Color(0, 0, 0);

    private static final ItemStack[] ICONS = new ItemStack[TYPES.length];

    private boolean open;
    private double openAnim;
    private double panelX = -1.0D;
    private double panelY = -1.0D;
    private int screenWidth;
    private int screenHeight;

    private boolean draggingPanel;
    private double grabX;
    private double grabY;

    private int dragType = -1;
    private int dragSource = -1;

    private HotbarLayoutSetting layout;

    private static HotbarLayoutSetting requested;

    public static void request(HotbarLayoutSetting layout) {
        requested = layout;
    }

    private void takePanelRequest() {
        if (requested != null) {
            open(requested);
            requested = null;
        }
    }

    public void open(HotbarLayoutSetting layout) {
        this.layout = layout;
        this.open = true;
        this.dragType = -1;
        this.dragSource = -1;
        this.draggingPanel = false;
    }

    public void close() {
        this.open = false;
        this.dragType = -1;
        this.dragSource = -1;
        this.draggingPanel = false;
    }

    public boolean isMouseOver(int mouseX, int mouseY) {
        return layout != null && openAnim >= GuiMetrics.MIN_ALPHA
                && hovered(mouseX, mouseY, panelX, PANEL_WIDTH, panelY, revealedHeight());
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

        clampToScreen(screenWidth, screenHeight);
    }

    public void draw(int mouseX, int mouseY, double alpha) {
        if (draggingPanel && open) {
            panelX = mouseX - grabX;
            panelY = mouseY - grabY;
            clampToScreen(screenWidth, screenHeight);
        }

        if (layout == null || openAnim < GuiMetrics.MIN_ALPHA) {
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

        if (dragType >= 0) {
            drawItem(iconFor(dragType), mouseX - 10.0D, mouseY - 10.0D, 1.25D);
        }
    }

    private void drawPanel(int mouseX, int mouseY, double alpha) {
        CustomFontRenderer font = GuiDraw.font();
        CustomFontRenderer rowFont = GuiDraw.rowFont();
        int accent = GuiAccent.accentRgb();
        int textColor = GuiDraw.fade(Color.WHITE.getRGB(), alpha);
        double panelBottom = panelY + panelHeight();
        int[] slots = layout.getValue();

        Render2DUtils.drawCenteredGradientRect(panelX, panelY, panelX + PANEL_WIDTH, panelY + HEADER_HEIGHT,
                GuiDraw.fade(GuiAccent.accentDarker().getRGB(), alpha),
                GuiDraw.fade(GuiAccent.accentDarkest().getRGB(), alpha));
        GuiDraw.fill(panelX, panelY + HEADER_HEIGHT, panelX + PANEL_WIDTH, panelBottom,
                GuiDraw.fade(BgColors.MAIN_FULL_ALPHA.getRGB(), alpha * 0.8D));

        String title = "Hotbar Layout";
        double titleY = GuiDraw.textY(font, panelY, HEADER_HEIGHT);
        font.drawStringWithShadow(title, (float) GuiDraw.leftX(panelX), (float) titleY, textColor);
        font.drawStringWithShadow("X", (float) (panelX + PANEL_WIDTH - 14.0D), (float) titleY, textColor);

        drawCaption(rowFont, "Items", panelY + HEADER_HEIGHT + TOP_PAD, alpha);

        for (int i = 0; i < TYPES.length; i++) {
            drawItemCell(rowFont, i, itemCellX(i), itemCellY(i), accent, alpha, slots, mouseX, mouseY);
        }

        drawCaption(rowFont, "Hotbar", slotOriginY() - LABEL_GAP - SECTION_LABEL, alpha);

        double slotY = slotOriginY();
        double slotX = slotOriginX();

        GuiDraw.fill(slotX - 3.0D, slotY - 3.0D, slotX + HotbarLayoutSetting.SLOT_COUNT * SLOT_CELL + 3.0D, slotY + SLOT_CELL + 3.0D,
                GuiDraw.fade(STRIP.getRGB(), alpha * 0.35D));

        int hoverSlot = dragType >= 0 ? hitSlot(mouseX, mouseY) : -1;

        for (int i = 0; i < HotbarLayoutSetting.SLOT_COUNT; i++) {
            drawSlotCell(rowFont, i, slotCellX(i), slotY, accent, alpha, slots, mouseX, mouseY, i == hoverSlot);
        }

        drawFooter(rowFont, accent, alpha, mouseX, mouseY);
    }

    public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!open) {
            return false;
        }

        if (!hovered(mouseX, mouseY, panelX, PANEL_WIDTH, panelY, revealedHeight())) {
            return false;
        }

        if (hovered(mouseX, mouseY, panelX + PANEL_WIDTH - 18.0D, 18.0D, panelY, HEADER_HEIGHT) && mouseButton == 0) {
            close();
            return true;
        }

        if (hovered(mouseX, mouseY, panelX, PANEL_WIDTH, panelY, HEADER_HEIGHT) && mouseButton == 0) {
            draggingPanel = true;
            grabX = mouseX - panelX;
            grabY = mouseY - panelY;
            dragType = -1;
            dragSource = -1;
            return true;
        }

        if (mouseButton == 0 && hovered(mouseX, mouseY, clearX(), CLEAR_BUTTON_WIDTH, footerY(), FOOTER_HEIGHT)) {
            for (int i = 0; i < HotbarLayoutSetting.SLOT_COUNT; i++) {
                layout.setSlot(i, -1);
            }

            return true;
        }

        int slot = hitSlot(mouseX, mouseY);

        if (mouseButton == 1 && slot >= 0) {
            layout.setSlot(slot, -1);
            return true;
        }

        if (mouseButton != 0) {
            return true;
        }

        int type = hitType(mouseX, mouseY);

        if (type >= 0) {
            dragType = type;
            dragSource = -1;
            return true;
        }

        if (slot >= 0) {
            int assigned = layout.getValue()[slot];

            if (assigned >= 0) {
                dragType = assigned;
                dragSource = slot;
            }
        }

        return true;
    }

    public void mouseReleased(int mouseX, int mouseY) {
        if (!open) {
            return;
        }

        if (dragType >= 0) {
            int slot = hitSlot(mouseX, mouseY);

            if (slot >= 0) {
                int previous = layout.getValue()[slot];
                layout.setSlot(slot, dragType);

                if (dragSource >= 0 && dragSource != slot) {
                    layout.setSlot(dragSource, previous);
                }
            } else if (dragSource >= 0) {
                layout.setSlot(dragSource, -1);
            }

            dragType = -1;
            dragSource = -1;
            return;
        }

        draggingPanel = false;
    }

    public boolean handleEscape(int keyCode) {
        if (open && keyCode == 1) {
            close();
            return true;
        }

        return false;
    }

    private void drawCaption(CustomFontRenderer font, String text, double y, double alpha) {
        double left = panelX + SIDE;
        float width = font.getStringWidthF(text);

        font.drawStringWithShadow(text, (float) left, (float) y, GuiDraw.fade(Color.WHITE.getRGB(), alpha));

        double lineY = y + font.getHeight() / 2.0D;
        GuiDraw.fill(left + width + 6.0D, lineY, panelX + PANEL_WIDTH - SIDE, lineY + 1.0D,
                GuiDraw.fade(Color.WHITE.getRGB(), alpha * 0.12D));
    }

    private void drawFooter(CustomFontRenderer font, int accent, double alpha, int mouseX, int mouseY) {
        double y = footerY();
        double textY = GuiDraw.textY(font, y, FOOTER_HEIGHT);

        font.drawStringWithShadow("Drag to assign & Right Click to clear", (float) (panelX + SIDE / 1.8f), (float) textY,
                GuiDraw.fade(HOTBAR_DIM.getRGB(), alpha));

        double x = clearX();
        boolean hovered = hovered(mouseX, mouseY, x, CLEAR_BUTTON_WIDTH, y, FOOTER_HEIGHT);
        int base = HOTBAR_BASE.getRGB();
        int bg = hovered ? GuiDraw.mix(base, accent, 0.45D) : base;

        GuiDraw.fill(x, y, x + CLEAR_BUTTON_WIDTH, y + FOOTER_HEIGHT, GuiDraw.fade(bg, alpha));
        outline(x, y, x + CLEAR_BUTTON_WIDTH, y + FOOTER_HEIGHT,
                GuiDraw.fade(hovered ? accent : HOTBAR_BORDER.getRGB(), alpha));

        String label = "Clear";
        font.drawStringWithShadow(label, (float) GuiDraw.centerX(x, CLEAR_WIDTH + 10, font.getStringWidthF(label)), (float) textY,
                GuiDraw.fade(hovered ? Color.WHITE.getRGB() : HOTBAR_MUTED.getRGB(), alpha));
    }

    private int drawCellBase(double x, double y, double size, boolean active, boolean hovered, boolean target, int accent, double alpha) {
        int base = HOTBAR_BASE.getRGB();
        int bg = active ? GuiDraw.mix(base, accent, 0.3D) : (hovered ? GuiDraw.mix(base, HOTBAR_HOVER.getRGB(), 0.3D) : base);
        int border = target ? Color.WHITE.getRGB() : (active ? accent : HOTBAR_BORDER.getRGB());

        GuiDraw.fill(x + CELL_INSET, y + CELL_INSET, x + size - CELL_INSET, y + size - CELL_INSET, GuiDraw.fade(bg, alpha));
        outline(x + CELL_INSET, y + CELL_INSET, x + size - CELL_INSET, y + size - CELL_INSET, GuiDraw.fade(border, alpha));

        return bg;
    }

    private void drawItemCell(CustomFontRenderer font, int type, double cellX, double cellY,
                              int accent, double alpha, int[] slots, int mouseX, int mouseY) {
        boolean hovered = hoveredCell(mouseX, mouseY, cellX, cellY, ITEM_CELL);
        int firstSlot = firstSlot(type, slots);
        boolean placed = firstSlot >= 0;

        int bg = drawCellBase(cellX, cellY, ITEM_CELL, placed, hovered, false, accent, alpha);

        double iconSize = 16.0D * ITEM_ICON_SCALE;
        drawFadedItem(iconFor(type), cellX + (ITEM_CELL - iconSize) / 2.0D, cellY + 10.0D, ITEM_ICON_SCALE, alpha, bg);

        String label = GuiDraw.trim(font, TYPES[type].toString(), ITEM_CELL - 10.0D);
        int labelColor = GuiDraw.fade(placed ? Color.WHITE.getRGB() : HOTBAR_MUTED.getRGB(), alpha);
        double labelY = cellY + ITEM_CELL - font.getHeight() - 5.0D;

        font.drawStringWithShadow(label, (float) GuiDraw.centerX(cellX, ITEM_CELL, font.getStringWidthF(label)), (float) labelY, labelColor);

        if (placed) {
            String badge = String.valueOf(firstSlot + 1);
            font.drawStringWithShadow(badge, (float) (cellX + ITEM_CELL - 6.0D - font.getStringWidthF(badge)), (float) (cellY + 5.0D),
                    GuiDraw.fade(accent, alpha));
        }
    }

    private void drawSlotCell(CustomFontRenderer font, int slot, double cellX, double cellY,
                              int accent, double alpha, int[] slots, int mouseX, int mouseY, boolean target) {
        boolean hovered = hoveredCell(mouseX, mouseY, cellX, cellY, SLOT_CELL);
        int assigned = slots[slot];

        int bg = drawCellBase(cellX, cellY, SLOT_CELL, assigned >= 0, hovered, target, accent, alpha);

        if (assigned >= 0) {
            drawFadedItem(iconFor(assigned), cellX + (SLOT_CELL - 16.0D) / 2.0D, cellY + (SLOT_CELL - 16.0D) / 2.0D, 1.0D, alpha, bg);
        }

        int numberColor = GuiDraw.fade(assigned >= 0 ? Color.WHITE.getRGB() : HOTBAR_DIM.getRGB(), alpha);
        font.drawStringWithShadow(String.valueOf(slot + 1), (float) (cellX + 5.0D), (float) (cellY + 4.0D), numberColor);
    }

    private void drawFadedItem(ItemStack stack, double x, double y, double scale, double alpha, int backdrop) {
        if (alpha < MIN_ITEM_ALPHA) {
            return;
        }

        drawItem(stack, x, y, scale);

        if (alpha < 0.999D) {
            double size = 16.0D * scale;
            GuiDraw.fill(x, y, x + size, y + size, GuiDraw.fade(backdrop, 1.0D - alpha));
        }
    }

    private void drawItem(ItemStack stack, double x, double y, double scale) {
        if (stack == null) {
            return;
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0D);
        GlStateManager.scale(scale, scale, 1.0D);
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

    private void outline(double left, double top, double right, double bottom, int color) {
        GuiDraw.fill(left, top, right, top + 1.0D, color);
        GuiDraw.fill(left, bottom - 1.0D, right, bottom, color);
        GuiDraw.fill(left, top + 1.0D, left + 1.0D, bottom - 1.0D, color);
        GuiDraw.fill(right - 1.0D, top + 1.0D, right, bottom - 1.0D, color);
    }

    private static ItemStack iconFor(int type) {
        ItemStack cached = ICONS[type];

        if (cached == null) {
            cached = createIcon(type);
            ICONS[type] = cached;
        }

        return cached;
    }

    private static ItemStack createIcon(int type) {
        switch (TYPES[type]) {
            case WEAPON:
                return new ItemStack(Items.diamond_sword);
            case PICKAXE:
                return new ItemStack(Items.diamond_pickaxe);
            case AXE:
                return new ItemStack(Items.diamond_axe);
            case SHOVEL:
                return new ItemStack(Items.diamond_shovel);
            case BLOCK:
                return new ItemStack(Blocks.cobblestone);
            case BOW:
                return new ItemStack(Items.bow);
            case GAPPLE:
                return new ItemStack(Items.golden_apple);
            case POTION:
                return new ItemStack(Items.potionitem, 1, 16421);
            case CLUTCH:
                return new ItemStack(Items.water_bucket);
            case PROJECTILE:
                return new ItemStack(Items.snowball);
            case FOOD:
                return new ItemStack(Items.cooked_beef);
            default:
                return new ItemStack(Item.getItemFromBlock(Blocks.barrier));
        }
    }

    private int firstSlot(int type, int[] slots) {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == type) {
                return i;
            }
        }

        return -1;
    }

    private int hitType(int mouseX, int mouseY) {
        for (int i = 0; i < TYPES.length; i++) {
            if (hoveredCell(mouseX, mouseY, itemCellX(i), itemCellY(i), ITEM_CELL)) {
                return i;
            }
        }

        return -1;
    }

    private int hitSlot(int mouseX, int mouseY) {
        double cellY = slotOriginY();

        for (int i = 0; i < HotbarLayoutSetting.SLOT_COUNT; i++) {
            if (hoveredCell(mouseX, mouseY, slotCellX(i), cellY, SLOT_CELL)) {
                return i;
            }
        }

        return -1;
    }

    private double itemCellX(int index) {
        return itemOriginX() + (index % ITEM_COLUMNS) * ITEM_CELL;
    }

    private double itemCellY(int index) {
        return itemOriginY() + (index / ITEM_COLUMNS) * ITEM_CELL;
    }

    private double slotCellX(int index) {
        return slotOriginX() + index * SLOT_CELL;
    }

    private double itemOriginX() {
        return panelX + (PANEL_WIDTH - ITEM_COLUMNS * ITEM_CELL) / 2.0D;
    }

    private double itemOriginY() {
        return panelY + HEADER_HEIGHT + TOP_PAD + SECTION_LABEL + LABEL_GAP;
    }

    private double slotOriginX() {
        return panelX + (PANEL_WIDTH - HotbarLayoutSetting.SLOT_COUNT * SLOT_CELL) / 2.0D;
    }

    private double slotOriginY() {
        return itemOriginY() + itemRows() * ITEM_CELL + SECTION_GAP + SECTION_LABEL + LABEL_GAP;
    }

    private double footerY() {
        return slotOriginY() + SLOT_CELL + FOOTER_GAP;
    }

    private double clearX() {
        return panelX + PANEL_WIDTH - SIDE - CLEAR_WIDTH;
    }

    private int itemRows() {
        return (TYPES.length + ITEM_COLUMNS - 1) / ITEM_COLUMNS;
    }

    private double revealedHeight() {
        return HEADER_HEIGHT + (panelHeight() - HEADER_HEIGHT) * GuiMetrics.clamp01(openAnim);
    }

    private double panelHeight() {
        return HEADER_HEIGHT + TOP_PAD + SECTION_LABEL + LABEL_GAP + itemRows() * ITEM_CELL
                + SECTION_GAP + SECTION_LABEL + LABEL_GAP + SLOT_CELL + FOOTER_GAP + FOOTER_HEIGHT + BOTTOM_PAD;
    }

    private void clampToScreen(int screenWidth, int screenHeight) {
        panelX = GuiMetrics.clamp(panelX, 0.0D, Math.max(0.0D, screenWidth - PANEL_WIDTH));
        panelY = GuiMetrics.clamp(panelY, 0.0D, Math.max(0.0D, screenHeight - panelHeight()));
    }

    private boolean hoveredCell(int mouseX, int mouseY, double cellX, double cellY, double size) {
        return hovered(mouseX, mouseY, cellX + CELL_INSET, size - CELL_INSET * 2.0D, cellY + CELL_INSET, size - CELL_INSET * 2.0D);
    }

    private boolean hovered(int mouseX, int mouseY, double left, double width, double top, double height) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= top + height;
    }
}