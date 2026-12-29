package unlegit.focus.modules.impl.movement.speed.impl.verus;

import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class VerusGroundSpeedMode extends VerusSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (!MoveUtils.isMoving()) return;

        MoveUtils.strafe(0.32D);
    }

    @Override
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null) return;

        if (!MoveUtils.isMoving()) return;

        if (mc.thePlayer.ticksExisted % 9 == 0 && mc.thePlayer.onGround) mc.thePlayer.jump();

        event.setOnGround(true);
    }
}
