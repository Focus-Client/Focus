package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class NcpMaxMode extends NcpSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || !MoveUtils.isMoving()) return;

        MoveUtils.strafe(getAllowedHDist());
    }
}
