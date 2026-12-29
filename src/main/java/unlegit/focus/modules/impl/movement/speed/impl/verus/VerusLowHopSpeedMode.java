package unlegit.focus.modules.impl.movement.speed.impl.verus;

import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class VerusLowHopSpeedMode extends VerusSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (!MoveUtils.isMoving()) return;

        if (canAutoJump()) mc.thePlayer.jump();

        if (mc.thePlayer.ticksExisted % 7 == 0 && !mc.thePlayer.onGround) {
            mc.thePlayer.motionY = -0.44D;
        }

        MoveUtils.strafe(0.32D);
    }
}
