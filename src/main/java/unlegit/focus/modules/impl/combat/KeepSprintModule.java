package unlegit.focus.modules.impl.combat;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.HitSlowDownEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.player.RotationUtils;

public class KeepSprintModule extends Module {

    public KeepSprintModule() {
        super("Keep Sprint", "Keeps you sprinting after attack", ModuleCategory.COMBAT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.FORCE_SPRINT);
    public static final NumberSetting attackMotion = number("Attack Motion", 1, 0, 1, 0.05, () -> mode.getValue() == Mode.MOTION);
    public static final NumberSetting chance = number("Chance", 100, 0, 100, 1, () -> mode.getValue() == Mode.MOTION);

    public enum Mode {
        FORCE_SPRINT("Force Sprint"),
        MOTION("Motion");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }
    }

    @EventLink
    public void onHitSlowDown(HitSlowDownEvent event) {

        if (mode.getValue() == Mode.MOTION) {
            if (chance.getValue() != 100.0D && Math.random() >= chance.getValue() / 100.0D) {
                return;
            }

            event.setSlowDown(attackMotion.getValue());
            event.setSprint(true);
        }
        if (mode.getValue() == Mode.FORCE_SPRINT) {
            // apparently all servers that use via version don't check for sprinting on item use or attack when < 1.9+ which IS NOT able to be done
            // on 1.8x clients (unless lag is in the context) this means you can sprint after attacking or using an item without any flags for some reason
            if (!mc.thePlayer.isCollidedHorizontally && mc.thePlayer.isSprinting() && mc.thePlayer.moveForward > 0 && mc.thePlayer.hurtTime <= 4 && RotationUtils.canSprintWithRotations()) {
                event.setSprint(true);
            }
        }
    }
}
