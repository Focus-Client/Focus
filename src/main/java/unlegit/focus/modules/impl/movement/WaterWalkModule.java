package unlegit.focus.modules.impl.movement;

import net.minecraft.block.BlockLiquid;
import net.minecraft.util.AxisAlignedBB;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.state.BlockCollisionEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class WaterWalkModule extends Module {

    public WaterWalkModule() {
        super("Water Walk", "Allows you to walk on water", ModuleCategory.MOVEMENT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.VANILLA);

    public enum Mode {
        VANILLA("Vanilla"),
        NCP("NCP");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (getSuffix() != mode.getValue().toString())
            setSuffix(mode.getValue().toString());

        if (mode.getValue() == Mode.NCP) {
            if (mc.thePlayer.ticksExisted % 2 == 0 && PlayerUtils.onLiquid()) {
                event.setPosY(event.getPosY() - 0.015625);
            }
        }
    }

    @EventLink
    public void onBlockCollision(BlockCollisionEvent event) {
        if (event.getBlock() instanceof BlockLiquid && !mc.gameSettings.keyBindSneak.isKeyDown()) {
            final int x = event.getBlockPos().getX();
            final int y = event.getBlockPos().getY();
            final int z = event.getBlockPos().getZ();

            event.setBoundingBox(AxisAlignedBB.fromBounds(x, y, z, x + 1, y + 1, z + 1));
        }
    }
}