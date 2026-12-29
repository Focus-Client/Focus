package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class NcpOldHopMode extends NcpSubMode {

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || !MoveUtils.isMoving()) return;

        if (!mc.thePlayer.isInWater()) {
            double spd = 0.0025D * SpeedModule.ncpSpeedMultiplier.getValue().doubleValue();
            double m = (float) (Math.sqrt(mc.thePlayer.motionX * mc.thePlayer.motionX + mc.thePlayer.motionZ * mc.thePlayer.motionZ) + spd);
            bop(m);
        }

        if (mc.thePlayer.offGroundTicks == 4) {
            mc.thePlayer.motionY -= 0.09800000190734863D;
        }

        if (getSpeed() < 0.312866806998394775D && movingTicks > 15) {
            MoveUtils.strafe(0.312866806998394775D);
        }

        if (MoveUtils.isMoving()) {
            float timerSpeed = (float) (1.337D - getSpeed());

            if (timerSpeed > 1.5F) timerSpeed = 1.5F;
            if (timerSpeed < 0.6F) timerSpeed = 0.6F;
            setTimer(timerSpeed);
        }
    }
}
