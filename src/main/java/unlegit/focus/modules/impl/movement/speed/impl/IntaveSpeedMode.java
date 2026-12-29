package unlegit.focus.modules.impl.movement.speed.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;

public final class IntaveSpeedMode extends SpeedMode {

    private static final float GROUND_SECOND_PASS = 1.0045F;
    private static final float AIR_Z = 1.001F;

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (canAutoJump()) mc.thePlayer.jump();

        if (mc.thePlayer.offGroundTicks == 1) {
            double boost = 1.005F * GROUND_SECOND_PASS;

            mc.thePlayer.motionX *= boost;
            mc.thePlayer.motionZ *= boost;
            return;
        }

        if (mc.thePlayer.offGroundTicks < 2 || mc.thePlayer.offGroundTicks > 6) return;

        mc.thePlayer.motionX *= 1.011F;
        mc.thePlayer.motionZ *= AIR_Z;
    }
}
