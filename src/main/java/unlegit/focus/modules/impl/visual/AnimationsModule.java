package unlegit.focus.modules.impl.visual;

import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.MultiModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class AnimationsModule extends Module {
    public AnimationsModule() {
        super("Animations", "Renders legacy 1.7 animations on the hand", ModuleCategory.VISUAL);
    }

    public static final ModeSetting<BlockAnimations> blockAnimations = mode("Block Animations", BlockAnimations.ONE_POINT_SEVEN);
    public static final MultiModeSetting<OldAnimations> oldAnimations = multimode("1.7 Animations", OldAnimations.values());
    public static final BoolSetting dontResetBlock = bool("Don't Reset Block", true);

    public enum OldAnimations {
        FOOD("Food"),
        POTION("Potion"),
        FIRST_PERSON("First Person"),
        THIRD_PERSON("Third Person"),
        PUNCHING_DURING_USAGE("Punching During Usage");

        private final String name;

        OldAnimations(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum BlockAnimations {
        ONE_POINT_SEVEN("1.7"),
        ONE_POINT_EIGHT("1.8"),
        NOOV("Noov"),
        INERTIA("Inertia"),
        SWING("Swing"),
        SWUNG("Swung"),
        SWONG("Swong"),
        SWONK("Swonk"),
        SWANG("Swang"),
        SWANK("Swank"),
        SWACK("Swack");
        public final String name;

        BlockAnimations(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

}
