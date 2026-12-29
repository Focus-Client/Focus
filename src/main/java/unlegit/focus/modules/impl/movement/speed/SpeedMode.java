package unlegit.focus.modules.impl.movement.speed;

import net.minecraft.init.Blocks;
import unlegit.focus.Focus;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.intefaces.IMinecraft;

public abstract class SpeedMode implements IMinecraft {

    public void onDisable() {
    }

    protected boolean canAutoJump() {
        if (!MoveUtils.isMoving()) return false;

        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) return false;

        if (!mc.thePlayer.onGround) return false;

        if (mc.gameSettings.keyBindJump.isKeyDown()) return false;

        if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) return false;

        return mc.theWorld.getBlockState(mc.thePlayer.getPosition()).getBlock() != Blocks.web;
    }

    public SpeedModule instance() {
        return Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class);
    }
}
