package unlegit.focus.core.gui.click.dropdown;

import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.gui.GuiAccent;
import unlegit.focus.core.gui.GuiDraw;
import unlegit.focus.core.gui.GuiMetrics;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.modules.Module;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class DropdownModuleRow {

    private static final Color LABEL_DIM = new Color(0x666666);
    private static final Color LABEL_BRIGHT = new Color(0xBBBBBB);
    private static final Color INDICATOR_DIM = new Color(0x555555);

    private final Module module;
    private final List<DropdownSettingRow> settings = new ArrayList<>();

    double x;
    double y;
    double width;
    double height;

    private double drawTop;
    private double drawBottom;
    private double viewTop = -Double.MAX_VALUE;
    private double viewBottom = Double.MAX_VALUE;

    @Setter
    @Getter
    private boolean expanded;
    private boolean binding;

    private double hoverAnim;
    private double enabledAnim;
    private double expandAnim;

    public DropdownModuleRow(Module module) {
        this.module = module;

        for (Setting<?> setting : module.getSettings()) {
            DropdownSettingRow row = DropdownSettingRow.create(setting, settings);

            if (row != null) {
                settings.add(row);
            }
        }
    }

    public Module module() {
        return module;
    }

    public List<DropdownSettingRow> settingRows() {
        return settings;
    }

    public void tick(int mouseX, int mouseY) {
        boolean hovered = isHovered(mouseX, mouseY);

        hoverAnim = GuiMetrics.approach(hoverAnim, hovered ? 1.0D : 0.0D, GuiMetrics.HOVER_SPEED);
        enabledAnim = GuiMetrics.approach(enabledAnim, module.isEnabled() ? 1.0D : 0.0D,
                GuiMetrics.ENABLE_SPEED);
        expandAnim = GuiMetrics.approach(expandAnim, expanded ? 1.0D : 0.0D, GuiMetrics.EXPAND_SPEED);

        double childrenHeight = 0.0D;

        for (DropdownSettingRow row : settings) {
            if (!row.setting().isVisible()) {
                continue;
            }

            row.x = x + GuiMetrics.PADDING * 2.0D;
            row.y = y + GuiMetrics.ROW_HEIGHT + childrenHeight * expandAnim;
            row.width = width - GuiMetrics.PADDING * 2.0D;

            row.tick(mouseX, mouseY);

            childrenHeight += row.height;
        }

        this.height = GuiMetrics.ROW_HEIGHT + childrenHeight * expandAnim;
    }

    public double bottomPadding() {
        if (expandAnim <= 0.005D) {
            return 0.0D;
        }

        for (DropdownSettingRow row : settings) {
            if (row.setting().isVisible()) {
                return GuiMetrics.PADDING * expandAnim;
            }
        }

        return 0.0D;
    }

    public void setViewport(double viewTop, double viewBottom) {
        this.viewTop = viewTop;
        this.viewBottom = viewBottom;
    }

    public void applyClip(double viewTop, double viewBottom) {
        this.viewTop = viewTop;
        this.viewBottom = viewBottom;

        drawTop = Math.max(y, viewTop);
        drawBottom = Math.min(y + height, viewBottom);

        for (DropdownSettingRow row : settings) {
            if (row.setting().isVisible()) {
                row.applyClip(viewTop, viewBottom);
            }
        }
    }

    public void draw(int mouseX, int mouseY, double alpha) {
        if (alpha < GuiMetrics.MIN_ALPHA || drawBottom <= drawTop) {
            return;
        }

        boolean clipped = drawTop > y + 0.01D || drawBottom < y + height - 0.01D || expandAnim < 0.999D;

        if (clipped) {
            GuiDraw.pushClip(x, drawTop, x + width, drawBottom);
        }

        try {
            drawContent(mouseX, mouseY, alpha);
        } finally {
            if (clipped) {
                GuiDraw.popClip();
            }
        }
    }

    private void drawContent(int mouseX, int mouseY, double alpha) {
        if (hoverAnim > 0.01D) {
            GuiDraw.fill(x, y, x + width, y + GuiMetrics.ROW_HEIGHT,
                    GuiDraw.fade(Color.WHITE.getRGB(), hoverAnim * 0.12D * alpha));
        }

        CustomFontRenderer font = GuiDraw.font();
        double textY = GuiDraw.textY(font, y, GuiMetrics.ROW_HEIGHT);

        String indicator = binding ? "?" : settings.isEmpty() ? "" : expandAnim > 0.5D ? "-" : "+";
        double indicatorWidth = font.getStringWidthF(indicator);
        String label = GuiDraw.trim(font, module.getLabel(),
                width - GuiMetrics.PADDING * 6.0D - indicatorWidth);

        int labelColour = GuiDraw.mix(LABEL_DIM, LABEL_BRIGHT, hoverAnim);
        int textColour = binding
                ? GuiDraw.fade(GuiAccent.accentRgb(), alpha)
                : GuiDraw.fade(GuiDraw.mix(labelColour, Color.WHITE.getRGB(), enabledAnim), alpha);

        font.drawStringWithShadow(label, (float) GuiDraw.leftX(x), (float) textY, textColour);

        if (!indicator.isEmpty()) {
            int indicatorColour = GuiDraw.mix(INDICATOR_DIM.getRGB(), Color.WHITE.getRGB(),
                    Math.max(expandAnim, enabledAnim));

            font.drawStringWithShadow(indicator,
                    (float) (x + width - 2.0D - GuiMetrics.PADDING - indicatorWidth), (float) textY,
                    GuiDraw.fade(indicatorColour,
                            alpha * (binding ? 1.0D : 1.0D - 4.0D * expandAnim * (1.0D - expandAnim))));
        }

        if (expandAnim <= 0.005D) {
            return;
        }

        GuiDraw.accentTrack(x + GuiMetrics.PADDING,
                textY + font.getHeight() + GuiMetrics.PADDING, y + height,
                alpha * 0.9D * expandAnim);

        for (DropdownSettingRow row : settings) {
            if (!row.setting().isVisible() || row.reveal() < GuiMetrics.MIN_ALPHA) {
                continue;
            }

            row.draw(mouseX, mouseY, alpha);
        }
    }

    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (!inViewport(mouseY)) {
            return;
        }

        if (expandAnim > 0.5D) {
            for (DropdownSettingRow row : settings) {
                if (!row.setting().isVisible()) {
                    continue;
                }

                if (row.reveal() >= 0.5D && hovered(mouseX, mouseY, row.x, row.width, row.y, row.height)) {
                    row.mouseClicked(mouseX, mouseY, mouseButton);
                    return;
                }
            }
        }

        if (!isHovered(mouseX, mouseY)) {
            return;
        }

        if (mouseButton == 0) {
            module.toggle();
        } else if (mouseButton == 1) {
            expanded = !expanded;
        } else if (mouseButton == 2) {
            binding = true;
        }
    }

    public void mouseReleased(int mouseX, int mouseY, int state) {
        for (DropdownSettingRow row : settings) {
            row.mouseReleased(mouseX, mouseY, state);
        }
    }

    public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        for (DropdownSettingRow row : settings) {
            row.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        }
    }

    public boolean keyTyped(char typedChar, int keyCode) {
        if (!binding) {
            return false;
        }

        module.setKey(keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_BACK ? 0 : keyCode);
        binding = false;
        return true;
    }

    public boolean isHovered(int mouseX, int mouseY) {
        return inViewport(mouseY) && hovered(mouseX, mouseY, x, width, y, GuiMetrics.ROW_HEIGHT);
    }

    private boolean inViewport(double mouseY) {
        return mouseY >= viewTop && mouseY <= viewBottom;
    }

    private static boolean hovered(int mouseX, int mouseY, double left, double width, double top, double height) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= top + height;
    }
}
