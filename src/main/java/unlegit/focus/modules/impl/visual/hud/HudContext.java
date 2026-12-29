package unlegit.focus.modules.impl.visual.hud;

import net.minecraft.client.Minecraft;
import unlegit.focus.core.events.impl.render.Render2DEvent;
import unlegit.focus.core.font.CustomFontRenderer;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.datatypes.tuples.Pair;

import java.awt.*;

public final class HudContext {

    private final HudModule hud;
    private final Render2DEvent event;
    private final Pair<Color, Color> colors;
    private final int startY;

    public HudContext(HudModule hud, Render2DEvent event) {
        this.hud = hud;
        this.event = event;
        this.colors = ColorUtils.getGradient();
        this.startY = HudModule.watermark.getValue().isEmpty() ? 8 : 18;
    }

    public Minecraft minecraft() {
        return Minecraft.getMinecraft();
    }

    public HudModule hud() {
        return hud;
    }

    public Render2DEvent event() {
        return event;
    }

    public CustomFontRenderer font() {
        float resolution = (float) HudModule.scale();

        return HudModule.customFont.getValue()
                ? FontUtils.getFont("focus", 18, resolution)
                : FontUtils.getFont("mc", 18, resolution);
    }

    public CustomFontRenderer font(float scale) {
        if (scale == 1.0F) {
            return font();
        }

        String name = HudModule.customFont.getValue() ? "focus" : "mc";
        return FontUtils.getScaledFont(name, 18, scale, (float) HudModule.scale());
    }

    public float scale() {
        return (float) HudModule.scale();
    }

    public Pair<Color, Color> colors() {
        return colors;
    }

    public int startY() {
        return startY;
    }
}
