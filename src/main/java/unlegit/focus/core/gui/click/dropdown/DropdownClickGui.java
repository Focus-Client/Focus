package unlegit.focus.core.gui.click.dropdown;

import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.core.gui.GuiClock;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.core.gui.click.AnimeGirlRenderer;
import unlegit.focus.core.gui.click.ClickTooltip;
import unlegit.focus.core.gui.click.BedDefensePanel;
import unlegit.focus.core.gui.click.HotbarLayoutPanel;
import unlegit.focus.core.gui.click.dropdown.setting.DropdownSectionRow;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.visual.ClickGuiModule;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DropdownClickGui extends GuiScreen {

    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<DropdownCategory> categories = new ArrayList<>();
    private final Map<String, Boolean> expandedState = new HashMap<>();
    private final HotbarLayoutPanel hotbarPanel = new HotbarLayoutPanel();
    private final BedDefensePanel bedPanel = new BedDefensePanel();
    private final ClickTooltip tooltip = new ClickTooltip();

    private ClickGuiModule guiMod;

    @Getter
    private boolean closing;
    private boolean terminated;
    private double openAnim;

    private double offsetX;
    private double offsetY;

    private DropdownCategory draggedCategory;
    private boolean forwardingClick;

    private double guiScale() {
        return ClickGuiModule.guiScale();
    }

    private int localX(int mouseX) {
        return (int) Math.round(GuiScale.toLocalX(mouseX, width / 2.0D, guiScale()));
    }

    private int localY(int mouseY) {
        return (int) Math.round(GuiScale.toLocalY(mouseY, height / 2.0D, guiScale()));
    }

    @Override
    public void initGui() {
        if (guiMod == null) {
            guiMod = ClickGuiModule.instance();
        }

        if (guiMod != null) {
            offsetX = guiMod.getGuiOffsetX();
            offsetY = guiMod.getGuiOffsetY();
        }

        draggedCategory = null;

        if (keepExpanded()) {
            captureExpandedState();
        }

        categories.clear();

        for (ModuleCategory category : ModuleCategory.values()) {
            DropdownCategory row = new DropdownCategory(category);

            if (guiMod != null) {
                double[] saved = guiMod.getPanelOffset("cat:" + category.name());

                if (saved != null) {
                    row.setOffset(saved[0], saved[1]);
                }
            }

            categories.add(row);
        }

        DropdownCategory configs = new DropdownConfigCategory();

        if (guiMod != null) {
            double[] saved = guiMod.getPanelOffset(categoryKey(configs));

            if (saved != null) {
                configs.setOffset(saved[0], saved[1]);
            }
        }

        categories.add(configs);

        if (keepExpanded()) {
            applyExpandedState();
        }

        FadeComponent.guiFadeIn();
        closing = false;
        terminated = false;
        openAnim = 0.0D;

        GuiClock.reset();
        layoutCategories();

        super.initGui();
    }

    private boolean keepExpanded() {
        return guiMod != null && ClickGuiModule.keepExpanded().getValue();
    }

    private void captureExpandedState() {
        expandedState.clear();

        for (DropdownCategory category : categories) {
            expandedState.put(categoryKey(category), category.isExpanded());

            for (DropdownModuleRow module : category.moduleRows()) {
                String moduleKey = moduleKey(category, module);

                expandedState.put(moduleKey, module.isExpanded());
                captureRowStates(moduleKey, module.settingRows());
            }
        }
    }

    private void captureRowStates(String prefix, List<DropdownSettingRow> rows) {
        for (DropdownSettingRow row : rows) {
            if (!row.isExpandable()) {
                continue;
            }

            String key = prefix + "|" + settingKey(row);

            expandedState.put(key, row.isExpanded());

            if (row instanceof DropdownSectionRow) {
                captureRowStates(key, ((DropdownSectionRow) row).childRows());
            }
        }
    }

    private void applyExpandedState() {
        for (DropdownCategory category : categories) {
            Boolean categoryExpanded = expandedState.get(categoryKey(category));

            if (categoryExpanded != null) {
                category.setExpanded(categoryExpanded);
            }

            for (DropdownModuleRow module : category.moduleRows()) {
                String moduleKey = moduleKey(category, module);
                Boolean moduleExpanded = expandedState.get(moduleKey);

                if (moduleExpanded != null) {
                    module.setExpanded(moduleExpanded);
                }

                applyRowStates(moduleKey, module.settingRows());
            }
        }
    }

    private void applyRowStates(String prefix, List<DropdownSettingRow> rows) {
        for (DropdownSettingRow row : rows) {
            if (!row.isExpandable()) {
                continue;
            }

            String key = prefix + "|" + settingKey(row);
            Boolean expanded = expandedState.get(key);

            if (expanded != null) {
                row.setExpanded(expanded);
            }

            if (row instanceof DropdownSectionRow) {
                applyRowStates(key, ((DropdownSectionRow) row).childRows());
            }
        }
    }

    private String categoryKey(DropdownCategory category) {
        return "cat:" + category.key();
    }

    private String moduleKey(DropdownCategory category, DropdownModuleRow module) {
        return "mod:" + category.key() + ":" + module.module().getClass().getName();
    }

    private String settingKey(DropdownSettingRow row) {
        Setting<?> setting = row.setting();

        return setting.getClass().getName() + ":" + setting.getLabel();
    }

    private void layoutCategories() {
        if (categories.isEmpty()) {
            return;
        }

        double totalWidth = groupWidth();
        double baseLeft = (width - totalWidth) / 2.0D + offsetX;
        double baseTop = GuiMetrics.TOP_Y + offsetY;
        double cursor = baseLeft;

        for (DropdownCategory category : categories) {
            category.applyLayout(cursor, baseTop, GuiMetrics.COLUMN_WIDTH, width, height);
            cursor += GuiMetrics.COLUMN_WIDTH + GuiMetrics.COLUMN_GAP;
        }
    }

    private double groupWidth() {
        int count = categories.size();

        return count * GuiMetrics.COLUMN_WIDTH + (count - 1) * GuiMetrics.COLUMN_GAP;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (guiMod != null) {
            guiMod.drawPreviousScreen(mouseX, mouseY, partialTicks);
        }

        if (terminated) {
            return;
        }

        mouseX = localX(mouseX);
        mouseY = localY(mouseY);

        // game crashed when click gui was disabled and re-enabled, so I made this.
        if (!Focus.INSTANCE.getModuleManager().getModule(ClickGuiModule.class).isEnabled() && !terminated) {
            beginClose();
        }

        GuiClock.tick();
        openAnim = GuiMetrics.approach(openAnim, closing ? 0.0D : 1.0D,
                closing ? GuiMetrics.CLOSE_SPEED : GuiMetrics.OPEN_SPEED);

        double alpha = openAnim;

        if (closing && alpha <= GuiMetrics.MIN_ALPHA) {
            terminated = true;

            if (guiMod != null) {
                guiMod.finishClose(this);
            } else {
                mc.displayGuiScreen(null);
            }
            return;
        }

        if (guiMod != null && guiMod.getPreviousScreen() == null) {
            Gui.drawRect(0.0D, 0.0D, width, height, GuiDraw.fade(0xFF000000, alpha * 0.5D));
        }

        GuiScale.push(width / 2.0D, height / 2.0D, guiScale());

        layoutCategories();

        double slide = closing ? 0.0D : GuiMetrics.SLIDE_OFFSET;

        for (int i = 0; i < categories.size(); i++) {
            DropdownCategory category = categories.get(i);

            category.setY(category.getY() + (1.0D - alpha) * slide);
            category.tick(mouseX, mouseY, availableHeight(category));
            category.draw(mouseX, mouseY, columnAlpha(i, alpha));
        }

        hotbarPanel.tick(width, height);
        hotbarPanel.draw(mouseX, mouseY, alpha);
        bedPanel.tick(width, height);
        bedPanel.draw(mouseX, mouseY, alpha);

        tooltip.update(hoveredModule(mouseX, mouseY));
        tooltip.tick();
        tooltip.draw(mouseX, mouseY, alpha, width, height, guiScale());

        AnimeGirlRenderer.render(ClickGuiModule.animeGirl.getValue(), width,
                height - GuiMetrics.BOTTOM_MARGIN - (alpha * 3), alpha);

        GuiScale.pop();

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private Module hoveredModule(int mouseX, int mouseY) {
        if (closing || draggedCategory != null) {
            return null;
        }

        for (DropdownCategory category : categories) {
            Module module = category.hoveredModule(mouseX, mouseY);

            if (module != null) {
                return module;
            }
        }

        return null;
    }

    private double availableHeight(DropdownCategory category) {
        return Math.max(0.0D, height - category.getY() - GuiMetrics.HEADER_HEIGHT
                - GuiMetrics.BOTTOM_MARGIN);
    }

    private double columnAlpha(int index, double alpha) {
        double stagger = index * GuiMetrics.STAGGER;

        return GuiMetrics.clamp01((alpha - stagger) / (1.0D - stagger));
    }

    public void beginClose() {
        if (!keepExpanded()) {
            hotbarPanel.close();
        }

        bedPanel.close();

        FadeComponent.guiFadeOut();
        closing = true;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        mouseX = localX(mouseX);
        mouseY = localY(mouseY);

        if (!closing) {
            if (bedPanel.mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }

            if (hotbarPanel.mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }

            if (mouseButton == 0 && startDrag(mouseX, mouseY)) {
                return;
            }

            for (DropdownCategory category : categories) {
                category.mouseClicked(mouseX, mouseY, mouseButton);
            }
        }

        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private boolean startDrag(int mouseX, int mouseY) {
        for (DropdownCategory category : categories) {
            if (!category.headerHovered(mouseX, mouseY)) {
                continue;
            }

            draggedCategory = category;
            category.beginDrag(mouseX, mouseY);

            return true;
        }

        return false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        GuiScreen previous = guiMod == null ? null : guiMod.getPreviousScreen();
        int eventX = Mouse.getEventX() * width / mc.displayWidth;
        int eventY = height - Mouse.getEventY() * height / mc.displayHeight - 1;

        if (previous != null && !closing && shouldForwardMouse(eventX, eventY)) {
            previous.handleMouseInput();
            return;
        }

        super.handleMouseInput();

        int wheel = Mouse.getEventDWheel();

        if (wheel == 0 || closing) {
            return;
        }

        int mouseX = localX(Mouse.getEventX() * width / mc.displayWidth);
        int mouseY = localY(height - Mouse.getEventY() * height / mc.displayHeight - 1);
        if (bedPanel.mouseScrolled(mouseX, mouseY, wheel)) {
            return;
        }

        double amount = -Math.signum(wheel) * GuiMetrics.SCROLL_STEP;

        for (DropdownCategory category : categories) {
            if (category.bodyHovered(mouseX, mouseY)) {
                category.scrollBy(amount);
                break;
            }
        }
    }

    private boolean shouldForwardMouse(int mouseX, int mouseY) {
        int button = Mouse.getEventButton();

        if (button != -1) {
            if (Mouse.getEventButtonState()) {
                forwardingClick = !isMouseOverClickGui(mouseX, mouseY);
                return forwardingClick;
            }

            boolean forward = forwardingClick;

            forwardingClick = false;
            return forward;
        }

        if (Mouse.getEventDWheel() != 0) {
            return !isMouseOverClickGui(mouseX, mouseY);
        }

        return forwardingClick;
    }

    private boolean isMouseOverClickGui(int mouseX, int mouseY) {
        int screenX = localX(mouseX);
        int screenY = localY(mouseY);

        if (bedPanel.isMouseOver(screenX, screenY)) {
            return true;
        }

        if (hotbarPanel.isMouseOver(screenX, screenY)) {
            return true;
        }

        for (DropdownCategory category : categories) {
            if (category.bodyHovered(screenX, screenY)) {
                return true;
            }
        }

        return false;
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        mouseX = localX(mouseX);
        mouseY = localY(mouseY);

        hotbarPanel.mouseReleased(mouseX, mouseY);
        bedPanel.mouseReleased(mouseX, mouseY);

        if (draggedCategory != null) {
            if (guiMod != null) {
                guiMod.setPanelOffset(categoryKey(draggedCategory),
                        draggedCategory.getOffsetX(), draggedCategory.getOffsetY());
            }

            draggedCategory = null;
            return;
        }

        for (DropdownCategory category : categories) {
            category.mouseReleased(mouseX, mouseY, state);
        }

        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        mouseX = localX(mouseX);
        mouseY = localY(mouseY);

        if (draggedCategory != null) {
            draggedCategory.drag(mouseX, mouseY);

            layoutCategories();
            return;
        }

        for (DropdownCategory category : categories) {
            category.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        }

        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (closing) {
            if (guiMod != null && keyCode == guiMod.getKey()) {
                closing = false;
                FadeComponent.guiFadeIn();
            }

            return;
        }

        if (bedPanel.keyTyped(typedChar, keyCode)) {
            return;
        }

        if (hotbarPanel.handleEscape(keyCode)) {
            beginClose();
            return;
        }

        for (DropdownCategory category : categories) {
            if (category.keyTyped(typedChar, keyCode)) {
                return;
            }
        }

        if (keyCode == Keyboard.KEY_ESCAPE || (guiMod != null && keyCode == guiMod.getKey())) {
            beginClose();
            return;
        }

        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        if (guiMod != null) {
            guiMod.clearPreviousScreen();
        }

        ClickGuiModule module = ClickGuiModule.instance();

        if (module != null) {
            module.setEnabled(false);
        }

        super.onGuiClosed();
    }

    @Override
    public void onResize(Minecraft mcIn, int w, int h) {
        super.onResize(mcIn, w, h);

        if (guiMod != null) {
            guiMod.resizePreviousScreen(w, h);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return guiMod != null && guiMod.backgroundPausesGame();
    }
}
