package unlegit.focus.scripting.api;

import net.minecraft.block.Block;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.BlockUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class WorldApi extends ApiSource {

    @Override
    public String namespace() {
        return "world";
    }

    private static String name(Block block) {
        return String.valueOf(Block.blockRegistry.getNameForObject(block));
    }

    private static BlockPos pos(ScriptGeneric g) {
        return new BlockPos(g.getArgDWord(0), g.getArgDWord(1), g.getArgDWord(2));
    }

    private static BlockPos posAt(ScriptGeneric g, int index) {
        return new BlockPos(g.getArgDWord(index), g.getArgDWord(index + 1), g.getArgDWord(index + 2));
    }

    private static EnumFacing facing(String name) {
        for (EnumFacing facing : EnumFacing.values()) {
            if (facing.name().equalsIgnoreCase(name)) {
                return facing;
            }
        }

        throw new IllegalArgumentException("facing must be up, down, north, south, west or east");
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("string block(double, double, double)",
                g -> g.setReturnString(name(BlockUtils.block(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)))));
        fn.accept("string blockRelative(double, double, double)",
                g -> g.setReturnString(name(BlockUtils.blockRelativeToPlayer(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)))));
        fn.accept("bool replaceable(int, int, int)", g -> bool(g, BlockUtils.isReplaceable(pos(g))));
        fn.accept("bool interactable(int, int, int)", g -> bool(g, BlockUtils.isInteractable(pos(g))));
        fn.accept("bool validBlock(double, double, double)", g -> bool(g, BlockUtils.isBlockValid(
                BlockUtils.block(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)))));
        fn.accept("bool overBlock(int, int, int)", g -> bool(g, mc.thePlayer != null && RayCastUtils.overBlock(
                new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch}, pos(g))));
        fn.accept("bool overBlock(float, float, int, int, int)", g -> bool(g, RayCastUtils.overBlock(
                new float[]{g.getArgFloat(0), g.getArgFloat(1)}, posAt(g, 2))));
        fn.accept("bool hitsFace(float, float, int, int, int, const string &in)", g -> bool(g, RayCastUtils.hitsFace(
                g.getArgFloat(0), g.getArgFloat(1), posAt(g, 2), facing(g.getArgString(5)))));
        fn.accept("Entity@ entityInSight(float, float, double, float)", g -> {
            MovingObjectPosition hit = RayCastUtils.rayCast(new float[]{g.getArgFloat(0), g.getArgFloat(1)},
                    g.getArgDouble(2), g.getArgFloat(3));
            g.setReturnObject(EntityType.handle(hit != null
                    && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY ? hit.entityHit : null));
        });
    }
}
