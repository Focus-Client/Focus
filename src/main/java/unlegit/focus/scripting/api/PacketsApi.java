package unlegit.focus.scripting.api;

import net.minecraft.block.material.Material;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.utilities.impl.client.PacketUtils;
import org.angelscript.ScriptCallback;
import unlegit.focus.components.impl.BadPacketsComponent;
import unlegit.focus.components.impl.BlinkComponent;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class PacketsApi extends ApiSource {

    private static final long mineRetryms = 10_000L;

    private BlockPos mineTarget;
    private long mineSentAt;

    @Override
    public String namespace() {
        return "packets";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void blink()", g -> BlinkComponent.enable(false));
        fn.accept("void blink(bool)", g -> BlinkComponent.enable(boolArg(g, 0)));
        fn.accept("void stopBlink()", g -> BlinkComponent.disable());
        fn.accept("bool blinking()", g -> bool(g, BlinkComponent.isEnabled()));
        fn.accept("bool bad()", g -> bool(g, BadPacketsComponent.bad()));
        fn.accept("bool bad(bool, bool, bool, bool, bool)", g -> bool(g, BadPacketsComponent.bad(
                boolArg(g, 0), boolArg(g, 1), boolArg(g, 2), boolArg(g, 3), boolArg(g, 4))));
        fn.accept("bool badSlot()", g -> bool(g, BadPacketsComponent.isSlot()));
        fn.accept("bool badAttack()", g -> bool(g, BadPacketsComponent.isAttack()));
        fn.accept("bool badSwing()", g -> bool(g, BadPacketsComponent.isSwing()));
        fn.accept("bool badBlock()", g -> bool(g, BadPacketsComponent.isBlock()));
        fn.accept("bool badInventory()", g -> bool(g, BadPacketsComponent.isInventory()));
        fn.accept("void mine()", g -> mine());
        fn.accept("void resetMine()", g -> mineTarget = null);
    }

    private void mine() {
        player();

        if (mineTarget != null && mc.theWorld.getBlockState(mineTarget).getBlock().getMaterial() != Material.air
                && System.currentTimeMillis() - mineSentAt < mineRetryms) {
            return;
        }

        MovingObjectPosition over = mc.objectMouseOver;

        if (over == null || over.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }

        BlockPos pos = over.getBlockPos();

        if (mc.theWorld.getBlockState(pos).getBlock().getMaterial() == Material.air) {
            return;
        }

        EnumFacing side = over.sideHit;
        PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.START_DESTROY_BLOCK, pos, side));
        mc.thePlayer.swingItem();
        PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK, pos, side));

        mineTarget = pos;
        mineSentAt = System.currentTimeMillis();
    }
}
