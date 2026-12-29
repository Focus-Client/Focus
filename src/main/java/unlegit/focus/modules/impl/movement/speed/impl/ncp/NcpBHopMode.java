package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class NcpBHopMode extends NcpSubMode {

    private static final double BUNNY_FRICTION = 159.9D;
    private static final double BUNNY_SLOPE = 0.66D;

    private double speed;

    @Override
    public void reset() {
        speed = 0.0D;
    }

    @Override
    public void onJump(JumpEvent event) {
        speed = getAllowedHDist();
    }

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        double hDist = getAllowedHDist();

        if (MoveUtils.isMoving()) {
            switch (mc.thePlayer.offGroundTicks) {
                case 0:
                    speed = hDist * 1.75D;
                    break;
                case 1:
                    speed -= BUNNY_SLOPE * (speed - hDist);
                    break;
                default:
                    speed -= speed / BUNNY_FRICTION;
                    break;
            }
        } else {
            speed = hDist;
        }

        event.setSpeed(Math.max(speed, hDist), Math.random() / 2000.0D);
    }
}
