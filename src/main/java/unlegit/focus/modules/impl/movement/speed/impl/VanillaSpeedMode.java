package unlegit.focus.modules.impl.movement.speed.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class VanillaSpeedMode extends SpeedMode {

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (!MoveUtils.isMoving()) return;

        MoveUtils.strafe(instance().speed.getValue().floatValue());

        if (canAutoJump()) mc.thePlayer.jump();
    }
}
