package unlegit.focus.utilities.impl.player;

import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.math.RayCastUtils;

public class ScaffoldUtils extends Utility {

    private static final int SEARCH_RADIUS = 4;
    private static final double TIE_EPSILON = 1.0E-6;
    private static final float[] YAW_OFFSETS = yawOffsets(20, 90);
    private static final float[] PITCH_OFFSETS = pitchOffsets(20);
    private static final float[] BACK_PITCH_OFFSETS = symmetricOffsets(3, 15);

    public static BlockInfo getBlockInfo(boolean keepY, int scaffoldStartY) {
        int baseY = MathHelper.floor_double(mc.thePlayer.posY);
        BlockPos targetPos = new BlockPos(
                MathHelper.floor_double(mc.thePlayer.posX),
                (keepY ? Math.min(baseY, scaffoldStartY) : baseY) - 1,
                MathHelper.floor_double(mc.thePlayer.posZ)
        );
        if (!BlockUtils.isReplaceable(targetPos)) {
            return null;
        }

        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        double reach = mc.playerController.getBlockReachDistance();
        double reachSq = reach * reach;
        double cullSq = (reach + 1.0) * (reach + 1.0);
        Vec3 targetCenter = new Vec3(targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5);

        BlockInfo best = null;
        double bestTargetDist = Double.MAX_VALUE;
        double bestEyeDist = Double.MAX_VALUE;
        boolean bestUp = false;

        for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS; x++) {
            for (int y = -SEARCH_RADIUS; y <= 0; y++) {
                for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS; z++) {
                    BlockPos pos = targetPos.add(x, y, z);

                    if (distanceSq(eyes, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > cullSq) continue;
                    if (BlockUtils.isReplaceable(pos) || BlockUtils.isInteractable(pos)) continue;

                    for (EnumFacing facing : EnumFacing.VALUES) {
                        if (facing == EnumFacing.DOWN) continue;

                        BlockPos neighbor = pos.offset(facing);
                        if (neighbor.getY() > targetPos.getY() || !BlockUtils.isReplaceable(neighbor)) continue;

                        Vec3 face = getFaceCenter(pos, facing);
                        double eyeDist = distanceSq(eyes, face.xCoord, face.yCoord, face.zCoord);
                        if (eyeDist > reachSq || !isFaceExposed(eyes, face, facing)) continue;

                        double targetDist = distanceSq(targetCenter, neighbor.getX() + 0.5, neighbor.getY() + 0.5, neighbor.getZ() + 0.5);
                        boolean up = facing == EnumFacing.UP;

                        boolean better;
                        if (best == null) {
                            better = true;
                        } else if (Math.abs(targetDist - bestTargetDist) > TIE_EPSILON) {
                            better = targetDist < bestTargetDist;
                        } else if (up != bestUp) {
                            better = up;
                        } else {
                            better = eyeDist < bestEyeDist;
                        }

                        if (better) {
                            best = new BlockInfo(pos, facing);
                            bestTargetDist = targetDist;
                            bestEyeDist = eyeDist;
                            bestUp = up;
                        }
                    }
                }
            }
        }

        return best;
    }

    private static boolean isFaceExposed(Vec3 eyes, Vec3 faceCenter, EnumFacing facing) {
        return (eyes.xCoord - faceCenter.xCoord) * facing.getFrontOffsetX()
                + (eyes.yCoord - faceCenter.yCoord) * facing.getFrontOffsetY()
                + (eyes.zCoord - faceCenter.zCoord) * facing.getFrontOffsetZ() > 0.0;
    }

    private static double distanceSq(Vec3 from, double x, double y, double z) {
        double dx = from.xCoord - x;
        double dy = from.yCoord - y;
        double dz = from.zCoord - z;
        return dx * dx + dy * dy + dz * dz;
    }

    public static Vec3 computeHitVec(BlockPos blockFace, EnumFacing enumFacing) {
        EnumFacing facing = enumFacing;

        double minMargin = 0.1;
        double maxMargin = 0.9;
        double randX = minMargin + Math.random() * (maxMargin - minMargin);
        double randY = minMargin + Math.random() * (maxMargin - minMargin);
        double randZ = minMargin + Math.random() * (maxMargin - minMargin);
        double x = (facing.getAxis() == EnumFacing.Axis.X) ? (facing == EnumFacing.EAST ? blockFace.getX() + 1.0 : blockFace.getX()) : blockFace.getX() + randX;
        double y = (facing.getAxis() == EnumFacing.Axis.Y) ? (facing == EnumFacing.UP ? blockFace.getY() + 1.0 : blockFace.getY()) : blockFace.getY() + randY;
        double z = (facing.getAxis() == EnumFacing.Axis.Z) ? (facing == EnumFacing.SOUTH ? blockFace.getZ() + 1.0 : blockFace.getZ()) : blockFace.getZ() + randZ;
        Vec3 hitVec = new Vec3(x, y, z);
        final MovingObjectPosition mop = RayCastUtils.rayCast(RotationComponent.rotations, mc.playerController.getBlockReachDistance());
        if (mop != null && mop.getBlockPos() != null && mop.hitVec != null && mop.getBlockPos().equals(blockFace) && mop.sideHit == facing) {
            double jitter = 0.03;
            double jX = (Math.random() - 0.5) * (jitter * 2);
            double jY = (Math.random() - 0.5) * (jitter * 2);
            double jZ = (Math.random() - 0.5) * (jitter * 2);
            double mopX = facing.getAxis() == EnumFacing.Axis.X ? mop.hitVec.xCoord : Math.max(blockFace.getX() + minMargin, Math.min(blockFace.getX() + maxMargin, mop.hitVec.xCoord + jX));
            double mopY = facing.getAxis() == EnumFacing.Axis.Y ? mop.hitVec.yCoord : Math.max(blockFace.getY() + minMargin, Math.min(blockFace.getY() + maxMargin, mop.hitVec.yCoord + jY));
            double mopZ = facing.getAxis() == EnumFacing.Axis.Z ? mop.hitVec.zCoord : Math.max(blockFace.getZ() + minMargin, Math.min(blockFace.getZ() + maxMargin, mop.hitVec.zCoord + jZ));
            hitVec = new Vec3(mopX, mopY, mopZ);
        }
        return hitVec;
    }

    public static void getYawOffsetRotations(BlockPos blockFace, EnumFacing enumFacing, float[] target) {
        final float yawBase = RotationUtils.getMovementYaw() + 90.0f;
        final float pitchBase = 90.0f;

        for (float yawOff : YAW_OFFSETS) {
            final float testYaw = MathHelper.wrapAngleTo180_float(yawBase + yawOff);
            for (float pitchOff : PITCH_OFFSETS) {
                final float testPitch = pitchBase + pitchOff;
                if (RayCastUtils.overBlock(new float[]{testYaw, testPitch}, enumFacing, blockFace, true)) {
                    target[0] = testYaw;
                    target[1] = testPitch;
                    return;
                }
            }
        }

        getRotationsToBlock(blockFace, enumFacing, target);
    }

    private static float[] pitchOffsets(int max) {
        final float[] offsets = new float[max + 1];
        for (int i = 0; i <= max; i++) {
            offsets[i] = -i;
        }
        return offsets;
    }

    private static float[] yawOffsets(int fineMax, int max) {
        final float[] offsets = new float[1 + fineMax * 2 + ((max - fineMax) / 2) * 2];
        int i = 0;
        offsets[i++] = 0.0f;
        for (int v = 1; v <= fineMax; v++) {
            offsets[i++] = -v;
            offsets[i++] = v;
        }
        for (int v = fineMax + 2; v <= max; v += 2) {
            offsets[i++] = -v;
            offsets[i++] = v;
        }
        return offsets;
    }

    public static Vec3 getFaceCenter(BlockPos pos, EnumFacing facing) {
        return new Vec3(
                pos.getX() + 0.5 + facing.getFrontOffsetX() * 0.5,
                pos.getY() + 0.5 + facing.getFrontOffsetY() * 0.5,
                pos.getZ() + 0.5 + facing.getFrontOffsetZ() * 0.5
        );
    }

    public static void getRotationsToBlock(BlockPos blockFace, EnumFacing enumFacing, float[] target) {
        aimAtFaceCenter(blockFace, enumFacing, target);

        final float yawBase = mc.thePlayer.rotationYaw - 180.0f;
        final float aimPitch = target[1];

        for (float yawOff : YAW_OFFSETS) {
            final float testYaw = MathHelper.wrapAngleTo180_float(yawBase + yawOff);
            for (float pitchOff : BACK_PITCH_OFFSETS) {
                final float testPitch = Math.max(-90.0f, Math.min(90.0f, aimPitch + pitchOff));
                if (RayCastUtils.overBlock(new float[]{testYaw, testPitch}, enumFacing, blockFace, true)) {
                    target[0] = testYaw;
                    target[1] = testPitch;
                    return;
                }
            }
        }

        aimAtFaceCenter(blockFace, enumFacing, target);
    }

    private static void aimAtFaceCenter(BlockPos blockFace, EnumFacing enumFacing, float[] target) {
        double x = blockFace.getX() + 0.5;
        double y = blockFace.getY() + 0.5;
        double z = blockFace.getZ() + 0.5;

        switch (enumFacing) {
            case DOWN:
                y = blockFace.getY();
                break;
            case UP:
                y = blockFace.getY() + 1.0;
                break;
            case NORTH:
                z = blockFace.getZ();
                break;
            case EAST:
                x = blockFace.getX() + 1.0;
                break;
            case SOUTH:
                z = blockFace.getZ() + 1.0;
                break;
            case WEST:
                x = blockFace.getX();
                break;
        }

        final double xDif = x - mc.thePlayer.posX;
        final double zDif = z - mc.thePlayer.posZ;
        final double yDif = y - (mc.thePlayer.posY + mc.thePlayer.getEyeHeight());
        final double xzDist = StrictMath.sqrt(xDif * xDif + zDif * zDif);

        target[0] = (float) (StrictMath.atan2(zDif, xDif) * 180.0D / StrictMath.PI) - 90.0F;
        target[1] = (float) (-(StrictMath.atan2(yDif, xzDist) * 180.0D / StrictMath.PI));
    }

    private static float[] symmetricOffsets(int step, int max) {
        final int count = max / step;
        final float[] offsets = new float[1 + count * 2];
        int i = 0;
        offsets[i++] = 0.0f;
        for (int k = 1; k <= count; k++) {
            offsets[i++] = -k * step;
            offsets[i++] = k * step;
        }
        return offsets;
    }

    public static int getBlockSlot() {
        for (int i = 0; i < 9; i++) {
            final ItemStack itemStack = mc.thePlayer.inventory.mainInventory[i];
            if (itemStack != null && itemStack.getItem() instanceof ItemBlock && itemStack.stackSize > 0) {
                final ItemBlock itemBlock = (ItemBlock) itemStack.getItem();
                if (BlockUtils.isBlockValid(itemBlock.getBlock())) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static int blockCount() {
        int count = 0;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.thePlayer.inventory.mainInventory[slot];
            if (stack != null && stack.getItem() instanceof ItemBlock && !BlockUtils.blacklist.contains(((ItemBlock) stack.getItem()).getBlock())) {
                count += stack.stackSize;
            }
        }
        return count;
    }

    public record BlockInfo(BlockPos blockPos, EnumFacing facing) {
    }
}