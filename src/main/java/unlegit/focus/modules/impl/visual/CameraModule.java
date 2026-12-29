package unlegit.focus.modules.impl.visual;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class CameraModule extends Module {
    public CameraModule() {
        super("Camera", "Modifies the camera and rendered hand appearance.", ModuleCategory.VISUAL);
    }

    public static final NumberSetting x = number("X", 0.0, -2.0, 2.0, 0.1);
    public static final NumberSetting y = number("Y", 0.0, -2.0, 2.0, 0.1);
    public static final NumberSetting z = number("Z", 0.0, -2.0, 2.0, 0.1);
    public static final NumberSetting scale = number("Scale", 1.0, 0.1, 2.0, 0.1);
    public static final NumberSetting slowdown = number("Slowdown", 1.0, 1.0, 15.0, 1.0);
    public static final NumberSetting hurtCamera = number("Hurt Camera", 0.0, 0.0, 2.0, 0.05);
    public static final NumberSetting viewBobbing = number("View Bobbing", 1.0, 0.0, 2.0, 0.05);
    public static final BoolSetting noFireOverlay = bool("No Fire Overlay", true);
    public static final BoolSetting noBlindness = bool("No Blindness", true);
    public static final BoolSetting noBossBar = bool("No Boss Bar", true);
    public static final BoolSetting noHasteSwing = bool("No Haste Swing", true);
    public static final BoolSetting fullBright = bool("Full Bright", false);

    // real 674 member btw
    public static float hurtCameraScale() {
        return scaleOf(true);
    }

    public static float viewBobbingScale() {
        return scaleOf(false);
    }

    private static float scaleOf(boolean hurt) {
        if (Focus.INSTANCE == null) {
            return 1.0F;
        }

        CameraModule module = Focus.INSTANCE.getModuleManager().getModule(CameraModule.class);

        if (module == null || !module.isEnabled()) {
            return 1.0F;
        }

        return (hurt ? module.hurtCamera : module.viewBobbing).getValue().floatValue();
    }

    private float originalGamma;
    private boolean gammaOverridden;

    @EventLink
    public void onTick(TickEvent event) {
        if (fullBright.getValue()) {
            if (!gammaOverridden) {
                originalGamma = mc.gameSettings.gammaSetting;
                mc.gameSettings.gammaSetting = 100.0F;
                gammaOverridden = true;
            }
        } else if (gammaOverridden) {
            restoreGamma();
        }
    }

    @Override
    public void onDisable() {
        restoreGamma();
    }

    private void restoreGamma() {
        if (!gammaOverridden) {
            return;
        }

        mc.gameSettings.gammaSetting = originalGamma > 10.0F ? 1.0F : originalGamma;
        gammaOverridden = false;
    }
}
