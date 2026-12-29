package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class NcpLowHopMode extends NcpSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || !MoveUtils.isMoving()) return;

        if (mc.thePlayer.offGroundTicks == 4 && mc.thePlayer.posY % 1.0D == 0.16610926093821377D) {
            mc.thePlayer.motionY = -0.09800000190734863D;
        }

        if (mc.thePlayer.offGroundTicks >= 6) {
            MoveUtils.strafe();
        }

        if (mc.thePlayer.onGround) {
            MoveUtils.strafe(Math.max(0.281D, getSpeed()));
        }

        if (getSpeedEffect() > 0 && mc.thePlayer.offGroundTicks == 3) {
            mc.thePlayer.motionX *= 1.2D;
            mc.thePlayer.motionZ *= 1.2D;
        }
    }
}
