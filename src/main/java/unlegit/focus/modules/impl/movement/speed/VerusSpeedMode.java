package unlegit.focus.modules.impl.movement.speed;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.movement.speed.impl.verus.VerusGroundSpeedMode;
import unlegit.focus.modules.impl.movement.speed.impl.verus.VerusLowHopSpeedMode;
import unlegit.focus.modules.impl.movement.speed.impl.verus.VerusSubMode;

public class VerusSpeedMode extends SpeedMode {

    public enum VerusMode {
        GROUND("Ground", new VerusGroundSpeedMode()),
        LOW_HOP("Low Hop", new VerusLowHopSpeedMode());

        private final String string;
        private final VerusSubMode instance;

        VerusMode(String string, VerusSubMode instance) {
            this.string = string;
            this.instance = instance;
        }

        public String toString() {
            return this.string;
        }

        public VerusSubMode instance() {
            return this.instance;
        }
    }

    private boolean active;
    private VerusMode currentMode;
    private VerusSubMode current;

    private void ensure() {
        VerusMode selected = SpeedModule.verusMode.getValue();
        boolean changed = !active || current == null || selected != currentMode;

        if (!changed) {
            return;
        }

        if (current != null) {
            current.onDisable();
        }

        active = true;
        currentMode = selected;
        current = selected.instance();
        current.reset();
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        ensure();
        current.onStrafe(event);
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null) return;

        ensure();
        current.onPreMotion(event);
    }

    @Override
    public void onDisable() {
        super.onDisable();

        if (current != null) {
            current.onDisable();
        }

        active = false;
        current = null;
        currentMode = null;
    }
}
