package unlegit.focus.modules.impl.movement;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.player.MoveUtils;

public class AntiWebModule extends Module {

    public AntiWebModule() {
        super("Anti Web", "Allows you to ignore web slowdowns", ModuleCategory.MOVEMENT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.IGNORE);

    public enum Mode {
        IGNORE("Ignore"),
        GRIM("Grim"),
        INTAVE("Intave");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (getSuffix() != mode.getValue().toString())
            setSuffix(mode.getValue().toString());

        if (!mc.thePlayer.isInWeb) return;
        if (!MoveUtils.isMoving()) return;

        if (mode.getValue() == Mode.INTAVE) {
            if (mc.thePlayer.onGround) {
                if (mc.thePlayer.ticksExisted % 3 == 0) {
                    MoveUtils.strafe(0.734F);
                } else {
                    mc.thePlayer.jump();
                    MoveUtils.strafe(0.346F);
                }
            }
        }

        if (mode.getValue() == Mode.GRIM) {
            MoveUtils.strafe(0.60D);
        }

        if (mode.getValue() == Mode.IGNORE) {
            mc.thePlayer.isInWeb = false;
        }
    }
}