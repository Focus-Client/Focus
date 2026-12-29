package unlegit.focus.modules.impl.visual;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.render.GlUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;

public class BlockHighlightModule extends Module {
    public BlockHighlightModule() {
        super("Block Highlight", "Draws a highlight on the selected block", ModuleCategory.VISUAL);
    }

    public static final ModeSetting<BoxMode> boxMode = mode("Box Mode", BoxMode.FILL);
    public static final NumberSetting lineWidth = number("Line Width", 1.5, 0.5, 5, 0.1, () -> boxMode.getValue() == BoxMode.OUTLINE || boxMode.getValue() == BoxMode.BOTH);
    public static final NumberSetting alpha = number("Alpha", 128, 0, 255, 1);

    public enum BoxMode {
        FILL("Fill"),
        OUTLINE("Outline"),
        BOTH("Both");

        public final String label;

        BoxMode(String label) {
            this.label = label;
        }

        public String toString() {
            return label;
        }
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (mc.gameSettings.hideGUI) {
            return;
        }

        if (mc.objectMouseOver == null) return;
        if (mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;

        BoxMode mode = boxMode.getValue();
        float normalizedAlpha = alpha.getValue().intValue() / 255.0f;
        float width = lineWidth.getValue().floatValue();

        float fillAlpha = mode == BoxMode.OUTLINE ? 0.0f : normalizedAlpha;
        float lineAlpha = mode == BoxMode.FILL ? 0.0f : normalizedAlpha;
        if (mode == BoxMode.FILL) width = 0.0f;

        BlockPos pos = mc.objectMouseOver.getBlockPos();
        float red = ColorUtils.getColor().getRed() / 255.0f;
        float green = ColorUtils.getColor().getGreen() / 255.0f;
        float blue = ColorUtils.getColor().getBlue() / 255.0f;

        GlStateManager.pushMatrix();
        GlUtils.start3D();
        Render3DUtils.drawBlockESP(pos, red, green, blue, fillAlpha, lineAlpha, width);
        GlUtils.stop3D();
        GlStateManager.popMatrix();
    }
}
