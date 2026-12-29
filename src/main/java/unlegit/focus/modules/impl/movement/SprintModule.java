package unlegit.focus.modules.impl.movement;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.player.MoveUtils;

public class SprintModule extends Module {

    public SprintModule() {
        super("Sprint", "Automatically sprints for you", ModuleCategory.MOVEMENT);
        this.toggle();
    }

    public static final BoolSetting omni = bool("Omni", false);

    // looked up lazily: resolving at class init would re-enter ModuleManager while it is still constructing
    private static ScaffoldModule scaffold() {
        if (Focus.INSTANCE == null) {
            return null;
        }
        return Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);
    }

    public static boolean isOmniActive() {
        if (Focus.INSTANCE == null) {
            return false;
        }
        SprintModule module = Focus.INSTANCE.getModuleManager().getModule(SprintModule.class);
        if (module != null && module.isEnabled() && module.omni.getValue()) {
            return true;
        }
        ScaffoldModule scaffold = scaffold();
        return scaffold != null && scaffold.isEnabled() && (scaffold.sprintMode.getValue() == ScaffoldModule.SprintMode.VANILLA || scaffold.sprintMode.getValue() == ScaffoldModule.SprintMode.NCP);
    }

    @EventLink
    public void onTick(TickEvent event) {
        ScaffoldModule scaffold = scaffold();
        boolean scaffolding = scaffold != null && scaffold.isEnabled() && scaffold.sprintMode.getValue() == ScaffoldModule.SprintMode.STOP_SPRINTING;
        setCancelled(scaffolding);

        if (mc.thePlayer == null || mc.theWorld == null || scaffolding) {
            return;
        }

        if (!omni.getValue())
            mc.gameSettings.keyBindSprint.setPressed(true);
        else
            mc.thePlayer.setSprinting(MoveUtils.canOmniSprint());
    }

    @Override
    public void onDisable() {
        if (!omni.getValue()) {
            if (mc.thePlayer != null && mc.gameSettings.keyBindSprint.isKeyDown())
                mc.gameSettings.keyBindSprint.setPressed(false);
        } else {
            if (mc.thePlayer != null && mc.thePlayer.isSprinting())
                mc.thePlayer.setSprinting(false);
        }
    }
}