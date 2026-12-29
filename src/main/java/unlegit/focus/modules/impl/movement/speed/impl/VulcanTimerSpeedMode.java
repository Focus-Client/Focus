package unlegit.focus.modules.impl.movement.speed.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class VulcanTimerSpeedMode extends SpeedMode {

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (!MoveUtils.isMoving()) {
            mc.timer.timerSpeed = 1.0F;
            return;
        }

        mc.timer.timerSpeed = mc.thePlayer.offGroundTicks >= 6 ? 1.09F : 1.0F;

        if (!mc.thePlayer.onGround) return;

        MoveUtils.strafe();

        if (canAutoJump()) mc.thePlayer.jump();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        mc.timer.timerSpeed = 1.0F;
    }
}
