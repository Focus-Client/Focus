package unlegit.focus.modules.impl.player.nofall.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;

public class RoundingNoFallMode extends NoFallMode {
    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (flightActive()) {
            return;
        }

        final double rounded = Math.round(event.getPosY() / 0.015625) * 0.015625;
        final float distance = mc.realFallDistance;

        if (distance > 3 && Math.abs(rounded - event.getPosY()) < 0.005) {
            mc.thePlayer.setPosition(mc.thePlayer.posX, rounded, mc.thePlayer.posZ);
            event.setOnGround(true);
            event.setPosY(rounded);
        }
    }
}
