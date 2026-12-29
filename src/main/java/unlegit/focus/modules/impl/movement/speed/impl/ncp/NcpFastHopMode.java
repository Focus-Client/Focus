package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class NcpFastHopMode extends NcpSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || !MoveUtils.isMoving()) return;

        MoveUtils.strafe(getSpeed() + 0.003D);
        setTimer(mc.thePlayer.ticksExisted % 5 == 0 ? 1.3F : 1.0F);
    }
}
