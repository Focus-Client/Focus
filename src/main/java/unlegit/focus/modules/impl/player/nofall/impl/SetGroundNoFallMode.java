package unlegit.focus.modules.impl.player.nofall.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;

public class SetGroundNoFallMode extends NoFallMode {
    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (flightActive()) {
            return;
        }

        event.setOnGround(true);
    }
}
