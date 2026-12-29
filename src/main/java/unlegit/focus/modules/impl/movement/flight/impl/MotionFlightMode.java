package unlegit.focus.modules.impl.movement.flight.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.flight.FlightMode;

public class MotionFlightMode extends FlightMode {
    @EventLink
    public void onStrafe(StrafeEvent event) {
        event.setSpeed(getFlightModule().motionSpeed.getValue());
        mc.thePlayer.motionY = mc.gameSettings.keyBindJump.isKeyDown() ? 0.5
                : mc.gameSettings.keyBindSneak.isKeyDown() ? -0.5 : 0;
    }

    private FlightModule getFlightModule() {
        if (Focus.INSTANCE == null) {
            return null;
        }
        return Focus.INSTANCE.getModuleManager().getModule(FlightModule.class);
    }
}
