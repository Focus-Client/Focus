package unlegit.focus.modules.impl.player.nofall;

import unlegit.focus.Focus;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.player.NoFallModule;
import unlegit.focus.utilities.intefaces.IMinecraft;

import java.util.Objects;

public abstract class NoFallMode implements IMinecraft {

    public void onDisable() {
    }

    //fix flight
    protected static boolean flightActive() {
        return Objects.requireNonNull(Focus.INSTANCE.getModuleManager().getModule(FlightModule.class)).isEnabled();
    }

    public static NoFallModule instance() {
        return Focus.INSTANCE.getModuleManager().getModule(NoFallModule.class);
    }
}
