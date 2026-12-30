package unlegit.focus.core.gui.click.dropdown;

import lombok.Getter;
import lombok.Setter;
import unlegit.focus.Focus;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.visual.ClickGuiModule;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class DropdownCategory {

    private static final Color ICON_DIM = new Color(0xCCCCCC);

    private final String key;
    private final String title;
    private final String icon;
    private final List<DropdownModuleRow> modules = new ArrayList<>();

    private double x;
    @Setter
    @Getter
    private double y;
    private double width;
    private double bodyHeight;
    private double collapseAnim = 1.0D;
    private double hoverAnim;

    private double baseX;
    private double baseY;
    private double screenWidth;
    private double screenHeight;

    @Getter
    private double offsetX;
    @Getter
    private double offsetY;

    private double dragStartMouseX;
    private double dragStartMouseY;
    private double dragStartOffsetX;
    private double dragStartOffsetY;

    private double contentHeight;
    private double maxViewHeight;
    private double maxScroll;
    private double scroll;
    private double scrollTarget;

    @Setter
    @Getter
    private boolean expanded = true;

    public DropdownCategory(ModuleCategory category) {
        this(category.name(), category.getName(), category.getIcon());

        for (Module module : Focus.INSTANCE.getModuleManager().getModulesInCategory(category)) {
            modules.add(new DropdownModuleRow(module));
        }
    }

    protected DropdownCategory(String key, String title, String icon) {
        this.key = key;
        this.title = title;
        this.icon = icon;
    }

    public void applyLayout(double baseX, double baseY, double width,
                            double screenWidth, double screenHeight) {
        this.baseX = baseX;
        this.baseY = baseY;
        this.width = width;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;

        clampPosition();
    }

    private void clampPosition() {
        double maxX = Math.max(0.0D, screenWidth - width);
        double maxY = Math.max(0.0D, screenHeight - GuiMetrics.HEADER_HEIGHT);

        offsetX = GuiMetrics.clamp(offsetX, -baseX, Math.max(-baseX, maxX - baseX));
        offsetY = GuiMetrics.clamp(offsetY, -baseY, Math.max(-baseY, maxY - baseY));

        x = GuiMetrics.clamp(baseX + offsetX, 0.0D, maxX);
        y = GuiMetrics.clamp(baseY + offsetY, 0.0D, maxY);
    }

    public void setOffset(double offsetX, double offsetY) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;

        clampPosition();
    }

    public void beginDrag(int mouseX, int mouseY) {
        dragStartMouseX = mouseX;
        dragStartMouseY = mouseY;
        dragStartOffsetX = offsetX;
        dragStartOffsetY = offsetY;
    }

    public void drag(int mouseX, int mouseY) {
        offsetX = dragStartOffsetX + (mouseX - dragStartMouseX);
        offsetY = dragStartOffsetY + (mouseY - dragStartMouseY);

        clampPosition();
    }

    public void scrollBy(double amount) {
        scrollTarget = GuiMetrics.clamp(scrollTarget + amount, 0.0D, maxScroll);
    }

    public boolean bodyHovered(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + width
                && mouseY >= y && mouseY <= y + GuiMetrics.HEADER_HEIGHT + bodyHeight;
    }

    public Module hoveredModule(int mouseX, int mouseY) {
        if (bodyHeight <= 0.5D) {
            return null;
        }

        for (DropdownModuleRow row : modules) {
            if (row.isHovered(mouseX, mouseY)) {
                return row.module();
            }
        }

        return null;
    }

    public String key() {
        return key;
    }

    protected double x() {
        return x;
    }

    protected double width() {
        return width;
    }

    public List<DropdownModuleRow> moduleRows() {
        return modules;
    }

    public void tick(int mouseX, int mouseY, double availableHeight) {
        collapseAnim = GuiMetrics.approach(collapseAnim, expanded ? 1.0D : 0.0D, GuiMetrics.EXPAND_SPEED);
        hoverAnim = GuiMetrics.approach(hoverAnim, headerHovered(mouseX, mouseY) ? 1.0D : 0.0D,
                GuiMetrics.HOVER_SPEED);

        maxViewHeight = Math.max(0.0D, availableHeight);
        maxScroll = Math.max(0.0D, contentHeight - maxViewHeight);
        scrollTarget = GuiMetrics.clamp(scrollTarget, 0.0D, maxScroll);
        scroll = GuiMetrics.approach(scroll, scrollTarget, GuiMetrics.SCROLL_SPEED);
        scroll = GuiMetrics.clamp(scroll, 0.0D, maxScroll);

        double bodyTop = y + GuiMetrics.HEADER_HEIGHT;
        double previousBottom = bodyTop + bodyHeight;
        double childY = bodyTop - scroll;
        double total = layoutRows(mouseX, mouseY, childY, bodyTop, previousBottom);

        contentHeight = total + lastRowPadding();
        maxScroll = Math.max(0.0D, contentHeight - maxViewHeight);
        scrollTarget = GuiMetrics.clamp(scrollTarget, 0.0D, maxScroll);
        scroll = GuiMetrics.clamp(scroll, 0.0D, maxScroll);

        bodyHeight = Math.min(contentHeight, maxViewHeight) * collapseAnim;

        clipRows(bodyTop, bodyTop + bodyHeight);
    }

    protected double layoutRows(int mouseX, int mouseY, double top, double bodyTop, double previousBottom) {
        double childY = top;

        for (DropdownModuleRow module : modules) {
            module.x = x;
            module.y = childY;
            module.width = width;
            module.setViewport(bodyTop, previousBottom);

            module.tick(mouseX, mouseY);

            childY += module.height;
        }

        return childY - top;
    }

    protected void clipRows(double top, double bottom) {
        for (DropdownModuleRow module : modules) {
            module.applyClip(top, bottom);
        }
    }

    protected void drawRows(int mouseX, int mouseY, double alpha) {
        for (DropdownModuleRow module : modules) {
            module.draw(mouseX, mouseY, alpha);
        }
    }

    protected void clickRows(int mouseX, int mouseY, int mouseButton) {
        for (DropdownModuleRow module : modules) {
            module.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    protected double lastRowPadding() {
        if (modules.isEmpty()) {
            return 0.0D;
        }

        return modules.get(modules.size() - 1).bottomPadding();
    }

    public void draw(int mouseX, int mouseY, double alpha) {
        if (alpha < GuiMetrics.MIN_ALPHA) {
            return;
        }

        CustomFontRenderer font = GuiDraw.font();
        CustomFontRenderer iconFont = GuiDraw.iconFont();
        double panelHeight = GuiMetrics.HEADER_HEIGHT + bodyHeight;

        Render2DUtils.drawCenteredGradientRect(x, y, x + width, y + GuiMetrics.HEADER_HEIGHT,
                GuiDraw.fade(GuiAccent.accentDarker().getRGB(), alpha),
                GuiDraw.fade(GuiAccent.accentDarkest().getRGB(), alpha));

        if (hoverAnim > 0.01D) {
            GuiDraw.fill(x, y, x + width, y + GuiMetrics.HEADER_HEIGHT,
                    GuiDraw.fade(Color.WHITE.getRGB(), hoverAnim * 0.07D * alpha));
        }

        int textColour = GuiDraw.fade(Color.WHITE.getRGB(), alpha);
        double textY = GuiDraw.textY(font, y, GuiMetrics.HEADER_HEIGHT);

        double iconWidth = iconFont.getStringWidthF(icon);
        String name = GuiDraw.trim(font, title,
                width - GuiMetrics.PADDING * 5.5D - iconWidth);

        font.drawStringWithShadow(name, (float) GuiDraw.leftX(x), (float) textY, textColour);

        int iconColour = GuiDraw.mix(ICON_DIM.getRGB(), Color.WHITE.getRGB(),
                Math.max(collapseAnim, hoverAnim));

        iconFont.drawStringWithShadow(icon,
                (float) (x + width - GuiMetrics.PADDING - iconWidth),
                icon.equals("D")
                        ? (float) GuiDraw.textY(iconFont, y, GuiMetrics.HEADER_HEIGHT) + 1.0F
                        : (float) GuiDraw.textY(iconFont, y, GuiMetrics.HEADER_HEIGHT),
                GuiDraw.fade(iconColour, alpha));

        if (bodyHeight > 0.0D) {
            GuiDraw.fill(x, y + GuiMetrics.HEADER_HEIGHT, x + width, y + panelHeight,
                    GuiDraw.fade(BgColors.MAIN_FULL_ALPHA.getRGB(), alpha * 0.8D));
        }

        drawRows(mouseX, mouseY, alpha);

        drawScrollbar(alpha);

        if (Focus.INSTANCE.getModuleManager().getModule(ClickGuiModule.class).outline().getValue()) {
            GuiDraw.outline(x, y, width, panelHeight, GuiMetrics.OUTLINE_THICKNESS,
                    GuiDraw.fade(GuiMetrics.OUTLINE, alpha));
            GuiDraw.outline(x, y, width, GuiMetrics.HEADER_HEIGHT, GuiMetrics.OUTLINE_THICKNESS,
                    GuiDraw.fade(GuiAccent.accent().getRGB(), alpha));
        }
    }

    private void drawScrollbar(double alpha) {
        if (maxScroll <= 0.5D || bodyHeight <= 0.5D || contentHeight <= 0.0D) {
            return;
        }

        double trackTop = y + GuiMetrics.HEADER_HEIGHT;
        double trackHeight = bodyHeight;
        double thumbHeight = Math.max(12.0D, trackHeight * (trackHeight / contentHeight));
        double thumbTop = trackTop + (trackHeight - thumbHeight) * GuiMetrics.clamp01(scroll / maxScroll);
        double left = x + width - GuiMetrics.SCROLLBAR_WIDTH - 1.0D;

        GuiDraw.fill(left, trackTop, left + GuiMetrics.SCROLLBAR_WIDTH, trackTop + trackHeight,
                GuiDraw.fade(0x000000, alpha * 0.25D));
        GuiDraw.fill(left, thumbTop, left + GuiMetrics.SCROLLBAR_WIDTH, thumbTop + thumbHeight,
                GuiDraw.fade(0xAAAAAA, alpha * 0.7D));
    }

    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (headerHovered(mouseX, mouseY)) {
            if (mouseButton == 1) {
                expanded = !expanded;
            }
            return;
        }

        if (!expanded) {
            return;
        }

        clickRows(mouseX, mouseY, mouseButton);
    }

    public void mouseReleased(int mouseX, int mouseY, int state) {
        for (DropdownModuleRow module : modules) {
            module.mouseReleased(mouseX, mouseY, state);
        }
    }

    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        for (DropdownModuleRow module : modules) {
            module.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        }
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        if (!expanded) {
            return false;
        }

        for (DropdownModuleRow module : modules) {
            if (module.keyTyped(typedChar, keyCode)) {
                return true;
            }
        }

        return false;
    }

    public boolean headerHovered(int mouseX, int mouseY) {
        return hovered(mouseX, mouseY, x, width, y);
    }

    private static boolean hovered(int mouseX, int mouseY, double left, double width, double top) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= top + GuiMetrics.HEADER_HEIGHT;
    }
}
