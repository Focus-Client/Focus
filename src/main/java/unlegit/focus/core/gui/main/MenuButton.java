package unlegit.focus.core.gui.main;

import net.minecraft.client.gui.Gui;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.render.Render2DUtils;

import java.awt.Color;

public class MenuButton {

    public static final float DEFAULT_WIDTH = 90f;

    public final String label;
    public final Runnable action;

    private Float widthOverride;
    private Float heightOverride;
    private Color textColor = MenuTheme.TEXT;

    public float x;
    public float y;
    public float width;
    public float height;
    public float hoverAnim;

    public MenuButton(String label, Runnable action) {
        this.label = label;
        this.action = action;
        this.widthOverride = DEFAULT_WIDTH;
    }

    public MenuButton(String label, Runnable action, float width) {
        this(label, action);
        this.widthOverride = width;
    }

    public MenuButton(String label, Runnable action, float width, float height) {
        this(label, action, width);
        this.heightOverride = height;
        this.width = width;
        this.height = height;
    }

    /** Uses a custom width while retaining the normal button height. */
    public MenuButton withWidth(float width) {
        this.widthOverride = width;
        return this;
    }

    /** Restores text-sized layout for this button. */
    public MenuButton autoWidth() {
        this.widthOverride = null;
        return this;
    }

    /** Uses the muted text tone while retaining the normal hover animation. */
    public MenuButton mutedText() {
        this.textColor = MenuTheme.TEXT_MUTE;
        return this;
    }

    public float getLayoutWidth(float textWidth) {
        return widthOverride == null ? textWidth + 16f : widthOverride;
    }

    public float getLayoutHeight(float textHeight) {
        return heightOverride == null ? textHeight + 10f : heightOverride;
    }

    /** Positions/sizes the button so its text box sits at (textX, textY) with the given metrics. */
    public void layout(float textX, float textY, float textWidth, float textHeight) {
        this.x = textX - 8f;
        this.y = textY - 5f;
        this.width = widthOverride == null ? textWidth + 16f : widthOverride;
        this.height = getLayoutHeight(textHeight);
    }

    /** Positions an icon-only or placeholder button with an explicit box. */
    public void layoutBox(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public void updateHover(float mouseX, float mouseY) {
        float target = isHovered(mouseX, mouseY) ? 1.00f : 0.00f;
        float speed = 12f / 1000;
        hoverAnim += (target - hoverAnim) * (1f - (float) Math.exp(-speed * Math.min(Render2DUtils.delta, 100f)));
    }

    public int getTextColor() {
        return ColorUtils.interpolateColor(textColor, ColorUtils.getMainColor(), hoverAnim);
    }

    /** Draws the box + animated hover accent line. Call font.drawString(label, x, y, getTextColor()) after this. */
    public void renderBox() {
        renderBox(1.0F);
    }

    public void renderBox(float outlineWidth) {
        renderBox(outlineWidth, MenuTheme.BUTTON.getRGB());
    }

    public void renderBox(float outlineWidth, int fillColor) {
        Gui.drawRectOutline(x, y, width, height, outlineWidth, fillColor, MenuTheme.BUTTON_OUTLINE.getRGB());

        if (hoverAnim > 0.01f) {
            float ease = 1f - (1f - hoverAnim) * (1f - hoverAnim);
            float half = (width / 2f) * ease;
            float mid = x + width / 2f;

            Render2DUtils.drawCenteredGradientRect(mid - half, y, mid + half, y + 0.5F,
                    ColorUtils.withAlpha(ColorUtils.getMainColor(), 50), ColorUtils.getMainColor().getRGB());
        }
    }

    public void mouseClicked() {
        if (action != null) {
            action.run();
        }
    }

    public boolean isHovered(float mouseX, float mouseY) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }
}
