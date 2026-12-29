package unlegit.focus.modules.impl.visual;

import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class MotionBlurModule extends Module {
    public MotionBlurModule() {
        super("Motion Blur", "Adds motion blur to the game.", ModuleCategory.VISUAL);
    }
    public static NumberSetting blurAmount = number("Blur Amount", 7.0, 0.0, 10.0, 0.1);
}
