package unlegit.focus.modules.impl.visual.hud.element;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import unlegit.focus.Focus;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.BgColors;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiClip;
import unlegit.focus.core.gui.GuiScale;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.modules.impl.visual.hud.HudBorders;
import unlegit.focus.modules.impl.visual.hud.HudContext;
import unlegit.focus.modules.impl.visual.hud.HudElement;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import unlegit.focus.utilities.impl.render.Render2DUtils;

public final class TabGuiElement implements HudElement {

    private static final float X = 2.0F;
    private static final float ROW = 10.0F;
    private static final float PANEL_GAP = 2.0F;
    private static final float ITEM_PAD = 4.0F;
    private static final float CATEGORY_WIDTH = 64.0F;
    private static final float CATEGORY_HEIGHT = 50.0F;
    private static final long TICK_MS = 5L;
    private static final int PANEL_BG = BgColors.MAIN.getRGB();

    private enum State {OPENING, NORMAL, CLOSING}

    private static final class Item {
        final Supplier<String> text;
        final Runnable press;
        final Runnable expand;
        float slide = 2.0F;

        Item(Supplier<String> text, Runnable press, Runnable expand) {
            this.text = text;
            this.press = press;
            this.expand = expand;
        }
    }

    private static final class Panel {
        final List<Item> items = new ArrayList<>();
        int selected;
        float selectorY;
        float reveal;
        float offsetX;
        float width;
        float height;
        float fixedWidth = -1.0F;
        float fixedHeight = -1.0F;
        boolean sized;
        State state = State.OPENING;
    }

    private final List<Panel> panels = new ArrayList<>();
    private long lastTick;

    @Override
    public void reset() {
        panels.clear();
        panels.add(categoryPanel());
    }

    private Panel categoryPanel() {
        Panel panel = new Panel();
        panel.fixedWidth = CATEGORY_WIDTH;
        panel.fixedHeight = CATEGORY_HEIGHT;
        for (ModuleCategory category : ModuleCategory.values()) {
            String name = category.getName();
            if (name.equalsIgnoreCase("HIDDEN") || name.equalsIgnoreCase("CONFIG") || name.equalsIgnoreCase("SCRIPTS"))
                continue;
            Runnable open = () -> openModules(category);
            panel.items.add(new Item(category::getName, open, open));
        }
        return panel;
    }

    private void openModules(ModuleCategory category) {
        Panel panel = new Panel();
        for (Module module : modules(category)) {
            panel.items.add(new Item(
                    () -> (module.isEnabled() ? "§f" : "§7") + module.getLabel(),
                    module::toggle,
                    module::toggle));
        }
        if (!panel.items.isEmpty()) panels.add(panel);
    }

    @Override
    public boolean isEnabled(HudModule hud) {
        return HudModule.tabGui.getValue();
    }

    @Override
    public void render(HudContext context) {
        HudModule hud = context.hud();
        if (panels.isEmpty()) reset();

        CustomFontRenderer font = context.font();
        float y = 2.0F;

        if (Focus.INSTANCE.getModuleManager().getModule(HudModule.class).isEnabled() && (HudModule.watermarkMode.getValue() == HudModule.WatermarkMode.LOGO) || !HudModule.watermark.getValue().isEmpty()) {
            switch (HudModule.watermarkMode.getValue()) {
                case SIMPLE:
                    y = 12.0F;
                    break;
                case LOGO:
                    y = 30.0F;
                    break;
                case FOCUS:
                    y = 16.0F;
                    break;
            }
        }

        long now = System.currentTimeMillis();
        boolean tick = now - lastTick >= TICK_MS;
        if (tick) lastTick = now;

        GuiScale.push(X, 2.0D, context.scale());

        List<Panel> remove = new ArrayList<>();
        List<Panel> snapshot = new ArrayList<>(panels);

        for (Panel panel : snapshot) {
            if (!panel.sized) size(panel, snapshot, font);

            float px = X + panel.offsetX;

            float clipRight = panel.state == State.CLOSING ? (int) px + (int) panel.reveal
                    : panel.state == State.OPENING ? px + panel.reveal : px + panel.width;
            GuiClip.begin(GuiScale.toScreenX(px), GuiScale.toScreenY(y),
                    GuiScale.toScreenX(clipRight), GuiScale.toScreenY(y + panel.height));

            Gui.drawRect((int) px, (int) y, (int) (px + panel.width), (int) (y + panel.height), PANEL_BG);
            Render2DUtils.drawCenteredGradientRect((int) px, (int) (y + panel.selectorY), (int) (px + panel.width), (int) (y + panel.selectorY + ROW),
                    GuiAccent.accentDarker().getRGB(), GuiAccent.accentDarkest().getRGB());

            if (tick) {
                panel.selectorY += (panel.selected * ROW - panel.selectorY) / 6.5F;
                if (panel.state == State.CLOSING) {
                    panel.reveal -= panel.offsetX / 18.0F;
                    if ((int) panel.reveal <= 0) remove.add(panel);
                } else if (panel.state == State.OPENING) {
                    panel.reveal += (panel.offsetX + panel.width) / 18.0F;
                    if ((int) panel.reveal >= (int) (panel.offsetX + panel.width)) panel.state = State.NORMAL;
                }
            }

            for (int i = 0; i < panel.items.size(); i++) {
                Item item = panel.items.get(i);
                font.drawStringWithShadow(item.text.get(), px + item.slide, y + i * ROW, 16777215);
                if (tick) item.slide += ((i == panel.selected ? 2 : 2) - item.slide) / 9.5F;
            }

            HudBorders.box((int) px, (int) y, (int) (px + panel.width) - (int) px, (int) (y + panel.height) - (int) y);

            if (HudBorders.enabled()) {
                int left = (int) px;
                int right = (int) (px + panel.width);
                int panelTop = (int) y;
                int panelBottom = (int) (y + panel.height);
                int selectorTop = (int) (y + panel.selectorY);
                int selectorBottom = (int) (y + panel.selectorY + ROW);
                int edge = GuiAccent.accentDarker().getRGB();

                int top = Math.max(panelTop + 1, selectorTop);
                int bottom = Math.min(panelBottom - 1, selectorBottom);

                if (bottom > top) {
                    Gui.drawRect(left, top, left + 1, bottom, edge);
                    Gui.drawRect(right - 1, top, right, bottom, edge);
                }

                if (selectorTop <= panelTop + 1) {
                    Gui.drawRect(left, panelTop, right, panelTop + 1, edge);
                }

                if (selectorBottom >= panelBottom - 1) {
                    Gui.drawRect(left, panelBottom - 1, right, panelBottom, edge);
                }
            }

            GuiClip.end();
        }

        panels.removeAll(remove);
        GuiScale.pop();
    }

    private void size(Panel panel, List<Panel> all, CustomFontRenderer font) {
        float offset = 0.0F;
        for (Panel other : all) {
            if (other == panel) break;
            offset += other.width + PANEL_GAP;
        }
        float width = 0.0F;
        for (Item item : panel.items) {
            width = Math.max(width, font.getStringWidth(strip(item.text.get())) + ITEM_PAD);
        }
        panel.offsetX = offset;
        panel.width = panel.fixedWidth >= 0.0F ? panel.fixedWidth : width;
        panel.height = panel.fixedHeight >= 0.0F ? panel.fixedHeight : panel.items.size() * ROW;
        panel.sized = true;
    }

    @Override
    public void onKeyPress(KeyPressEvent event) {
        if (!HudModule.tabGui.getValue()) return;
        if (Minecraft.getMinecraft().currentScreen instanceof GuiChat) return;
        if (panels.isEmpty()) reset();

        Panel last = panels.getLast();
        if (last.items.isEmpty()) return;

        int key = event.getKey();
        Item item = last.items.get(last.selected);

        if (key == Keyboard.KEY_RETURN) {
            if (item.press != null) item.press.run();
        } else if (key == Keyboard.KEY_RIGHT) {
            if (item.expand != null) item.expand.run();
        }

        if (key == Keyboard.KEY_UP) {
            if (last.selected - 1 >= 0) last.selected--;
        } else if (key == Keyboard.KEY_DOWN) {
            if (last.selected + 1 < last.items.size()) last.selected++;
        } else if (key == Keyboard.KEY_LEFT && panels.indexOf(last) != 0 && last.state != State.CLOSING) {
            last.reveal = last.width;
            last.state = State.CLOSING;
        }
    }

    private static String strip(String text) {
        return text.replaceAll("§.", "");
    }

    private List<Module> modules(ModuleCategory category) {
        return Focus.INSTANCE.getModuleManager().getModules().stream()
                .filter(module -> module.getCategory() == category).collect(Collectors.toList());
    }
}