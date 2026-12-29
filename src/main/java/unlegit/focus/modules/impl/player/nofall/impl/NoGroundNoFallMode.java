package unlegit.focus.modules.impl.player.nofall.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;

public class NoGroundNoFallMode extends NoFallMode {
    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (flightActive()) {
            return;
        }

        event.setOnGround(false);
        event.setPosY(event.getPosY() + Math.random() / 100000000000000000000f);
    }
}
