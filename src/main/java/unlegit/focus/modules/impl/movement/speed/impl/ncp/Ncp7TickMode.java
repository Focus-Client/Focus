package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class Ncp7TickMode extends NcpSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || !MoveUtils.isMoving()) return;

        MoveUtils.strafe();

        switch (mc.thePlayer.offGroundTicks) {
            case 4:
                mc.thePlayer.motionY -= 0.054F;
                break;
            case 5:
                mc.thePlayer.motionY -= 0.1F;
                break;
            case 6:
                mc.thePlayer.motionY -= 0.143F;
                break;
            case 7:
                mc.thePlayer.motionX *= 0.995F;
                mc.thePlayer.motionY -= 0.178F;
                mc.thePlayer.motionZ *= 0.995F;
                break;
        }
    }

    @Override
    public void onJump(JumpEvent event) {
        event.setJumpMotion(0.411F);
    }
}
