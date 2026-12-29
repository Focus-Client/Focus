package unlegit.focus.modules.impl.player.beddefense;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import unlegit.focus.utilities.Utility;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BedAnchor extends Utility {
    public final BlockPos origin;
    public final int forwardX;
    public final int forwardZ;
    public final int lateralX;
    public final int lateralZ;

    public BedAnchor(BlockPos origin, int forwardX, int forwardZ) {
        this.origin = origin;
        this.forwardX = forwardX;
        this.forwardZ = forwardZ;
        this.lateralX = -forwardZ;
        this.lateralZ = forwardX;
    }

    public boolean isBedPosition(BlockPos pos) {
        return origin.equals(pos) || origin.add(forwardX, 0, forwardZ).equals(pos);
    }

    public static BedAnchor findNearbyBed(Vec3 searchOrigin) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return null;
        }
        BlockPos origin = new BlockPos(mc.thePlayer);
        List<BlockPos> candidates = new ArrayList<>();
        for (int x = -6; x < 6; x++) {
            for (int y = -6; y < 6; y++) {
                for (int z = -6; z < 6; z++) {
                    BlockPos pos = origin.add(x, y, z);
                    if (mc.theWorld.getBlockState(pos).getBlock() == Blocks.bed) {
                        candidates.add(pos);
                    }
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(pos -> pos.distanceSqToCenter(
                mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ)));
        return candidates.isEmpty() ? null : fromBed(candidates.get(0), searchOrigin);
    }

    public BedDefensePlacement toPlacement(BlockPos pos, Block block) {
        int dx = pos.getX() - origin.getX();
        int dy = pos.getY() - origin.getY();
        int dz = pos.getZ() - origin.getZ();
        int longitudinal = dx * forwardX + dz * forwardZ;
        int lateral = dx * lateralX + dz * lateralZ;
        BedDefenseBlockType type = BedDefenseBlockType.OTHER;
        for (BedDefenseBlockType candidate : BedDefenseBlockType.values()) {
            if (candidate.blocks.contains(block)) {
                type = candidate;
                break;
            }
        }
        return new BedDefensePlacement(lateral, dy, longitudinal, type, Block.getIdFromBlock(block));
    }

    public static BedAnchor fromBed(BlockPos bed, Vec3 origin) {
        BlockPos[] parts = getBedParts(bed);
        if (parts.length != 2) {
            return null;
        }
        if (mc.theWorld.getBlockState(parts[0]).getBlock() != Blocks.bed
                || mc.theWorld.getBlockState(parts[1]).getBlock() != Blocks.bed) {
            return null;
        }
        BlockPos near = parts[0];
        BlockPos far = parts[1];
        if (near.distanceSqToCenter(origin.xCoord, origin.yCoord, origin.zCoord)
                > far.distanceSqToCenter(origin.xCoord, origin.yCoord, origin.zCoord)) {
            near = parts[1];
            far = parts[0];
        }
        return new BedAnchor(near, far.getX() - near.getX(), far.getZ() - near.getZ());
    }

    public static BlockPos[] getBedParts(BlockPos pos) {
        EnumFacing direction = EnumFacing.NORTH;
        var state = mc.theWorld.getBlockState(pos);
        if (state.getBlock() instanceof BlockBed) {
            direction = state.getValue(BlockBed.FACING);
            if (state.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD) {
                direction = direction.getOpposite();
            }
        }
        return new BlockPos[]{pos, pos.offset(direction)};
    }
}
