package unlegit.focus.modules.impl.movement;

import unlegit.focus.components.ComponentHandler;
import unlegit.focus.components.impl.StasisComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class StasisModule extends Module {
    public static final BoolSetting hypixelMode = bool("Hypixel Mode", false);
    public static final BoolSetting shiftPlaceThroughWalls = bool("Shift Place Through Walls", false, () -> hypixelMode.getValue());

    public StasisModule() {
        super("Stasis", "Holds you in place", ModuleCategory.MOVEMENT);
    }

    @Override
    public void onEnable() {
        StasisComponent stasis = ComponentHandler.getStasisComponent();
        if (stasis != null) {
            stasis.setHypixelMode(hypixelMode.getValue());
            stasis.setShiftPlaceThroughWalls(shiftPlaceThroughWalls.getValue());
            stasis.enable();
        }
    }

    @Override
    public void onDisable() {
        StasisComponent stasis = ComponentHandler.getStasisComponent();
        if (stasis != null) {
            stasis.disable();
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        StasisComponent stasis = ComponentHandler.getStasisComponent();
        if (stasis != null) {
            stasis.setHypixelMode(hypixelMode.getValue());
            stasis.setShiftPlaceThroughWalls(shiftPlaceThroughWalls.getValue());
        }
    }
}
