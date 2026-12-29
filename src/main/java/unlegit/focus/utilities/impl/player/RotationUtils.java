package unlegit.focus.utilities.impl.player;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.*;
import unlegit.focus.core.rendering.lwjgl.math.Vector2f;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.movement.SprintModule;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

public class RotationUtils extends Utility {

    private static final double HVH_INSET = 0.04;
    private static final double REFLECTION_ANGLE_WEIGHT = 0.5;
    private static final double REFLECTION_CENTER_WEIGHT = 10.0;
    public static final float FIXED_SPEED = 10.0F;

    private static float[] heldRotation;
    private static final double[] pointOffset = {0.5, 0.5, 0.5};
    private static int pointTicks;

    public static boolean isRotationMode(final KillAuraModule.Rotations rotationMode) {
        return KillAuraModule.rotations.getValue() == rotationMode;
    }

    public static boolean usesRotationSpeed() {
        return !isRotationMode(KillAuraModule.Rotations.HVH)
                && !isRotationMode(KillAuraModule.Rotations.MIMIC)
                && !isRotationMode(KillAuraModule.Rotations.NONE);
    }

    public static RotationComponent.MoveFix activeMoveFix() {
        return KillAuraModule.moveFix.getValue();
    }

    public static void resetHold() {
        heldRotation = null;
        pointTicks = 0;
    }

    public static float[] currentRotation() {
        return RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
    }

    public static boolean hitsTarget(final float[] rotation, final Entity target, final double reach) {
        if (rotation == null || target == null) return false;

        MovingObjectPosition hit = RayCastUtils.rayCast(rotation, (float) reach);
        return hit != null && hit.entityHit == target;
    }

    public static float[] holdRotation(final Supplier<float[]> generator, final Entity target, final double reach) {
        if (heldRotation == null || !hitsTarget(heldRotation, target, reach)) {
            heldRotation = generator.get();
        }

        return heldRotation;
    }

    public static float[] reflectionRotation(final EntityLivingBase target) {
        float[] candidate = getReflectionRotations(
                target,
                currentRotation(),
                KillAuraModule.reflectionSamples.getValue().intValue(),
                KillAuraModule.reflectionLookahead.getValue().intValue(),
                KillAuraModule.swingDistance.getValue().floatValue()
        );

        if (candidate != null && hitsTarget(candidate, target, KillAuraModule.swingDistance.getValue())) {
            return candidate;
        }

        return getRotationsToEntity(target);
    }

    public static float[] mimicRotation(final EntityLivingBase target) {
        if (target == null) return null;

        float[] aim = getRotationsToEntity(target);
        if (!isLookingAtPlayer(target)) return aim;

        float[] lookAtPlayer = getRotationsToVector(
                target.getPositionEyes(1.0f),
                mc.thePlayer.getPositionEyes(1.0f)
        );

        float yawOffset = MathHelper.wrapAngleTo180_float(target.rotationYaw - lookAtPlayer[0]);
        float pitchOffset = target.rotationPitch - lookAtPlayer[1];

        float[] mimicked = new float[]{aim[0] + yawOffset, aim[1] + pitchOffset};
        return hitsTarget(mimicked, target, KillAuraModule.swingDistance.getValue()) ? mimicked : aim;
    }

    public static boolean isLookingAtPlayer(final EntityLivingBase living) {
        if (mc.thePlayer == null) return false;

        Vec3 eyes = living.getPositionEyes(1.0f);
        Vec3 look = living.getVectorForRotation(living.rotationPitch, living.rotationYaw);
        double reach = living.getDistanceToEntity(mc.thePlayer) + 1.0;
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        AxisAlignedBB box = mc.thePlayer.getEntityBoundingBox().expand(0.1, 0.1, 0.1);

        return box.calculateIntercept(eyes, end) != null;
    }

    public static Vec3 resolveHitVec(final Entity target) {
        return switch (KillAuraModule.hitPoint.getValue()) {
            case CLOSEST -> getHitVec3(target);
            case HEAD -> getHitVec3(target, 0.92);
            case CHEST -> getHitVec3(target, 0.72);
            case BODY -> getHitVec3(target, 0.5);
            case FEET -> getHitVec3(target, 0.08);
            case RANDOMIZED -> {
                if (--pointTicks <= 0) {
                    rollPointOffset();
                }
                yield getBoxPoint(target, pointOffset[0], pointOffset[1], pointOffset[2]);
            }
        };
    }

    private static void rollPointOffset() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        pointOffset[0] = 0.2 + random.nextDouble() * 0.6;
        pointOffset[1] = 0.1 + random.nextDouble() * 0.8;
        pointOffset[2] = 0.2 + random.nextDouble() * 0.6;
        pointTicks = 6 + random.nextInt(10);
    }

    public static boolean canSprintWithRotations() {
        return (SprintModule.isOmniActive() || Math.abs(MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw) - MathHelper.wrapAngleTo180_float(RotationComponent.rotations[0])) < 90);
    }

    public static Vec3 getClosestPoint(final Vec3 from, final AxisAlignedBB box) {
        return new Vec3(
                MathUtils.clamp(from.xCoord, box.minX, box.maxX),
                MathUtils.clamp(from.yCoord, box.minY, box.maxY),
                MathUtils.clamp(from.zCoord, box.minZ, box.maxZ)
        );
    }

    public static Vec3 getBoxPoint(final Entity entity, final double fx, final double fy, final double fz) {
        final AxisAlignedBB box = entity.getEntityBoundingBox();

        return new Vec3(
                box.minX + (box.maxX - box.minX) * fx,
                box.minY + (box.maxY - box.minY) * fy,
                box.minZ + (box.maxZ - box.minZ) * fz
        );
    }

    public static Vec3 getHitVec3(final Entity entity) {
        return getClosestPoint(mc.thePlayer.getPositionEyes(1.0f), entity.getEntityBoundingBox());
    }

    public static Vec3 getHitVec3(final Entity entity, final double heightFraction) {
        return getBoxPoint(entity, 0.5, heightFraction, 0.5);
    }

    public static Vec3 getVelocity(final Entity entity) {
        return new Vec3(
                entity.posX - entity.lastTickPosX,
                entity.posY - entity.lastTickPosY,
                entity.posZ - entity.lastTickPosZ
        );
    }

    public static Vec3 getPredictedEyes(final double ticks) {
        final Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        final Vec3 velocity = getVelocity(mc.thePlayer);

        return eyes.addVector(velocity.xCoord * ticks, velocity.yCoord * ticks, velocity.zCoord * ticks);
    }

    public static AxisAlignedBB getPredictedBox(final Entity entity, final double ticks) {
        final Vec3 velocity = getVelocity(entity);

        return entity.getEntityBoundingBox().offset(velocity.xCoord * ticks, velocity.yCoord * ticks, velocity.zCoord * ticks);
    }

    public static float[] getRotationsToEntity(final Entity entity) {
        return getRotationsToVector(getHitVec3(entity));
    }

    public static float[] getRotationsToVector(final Vec3 target) {
        return getRotationsToVector(mc.thePlayer.getPositionEyes(1.0f), target);
    }

    public static float[] getRotationsToVector(final Vec3 from, final Vec3 target) {
        final double x = target.xCoord - from.xCoord;
        final double y = target.yCoord - from.yCoord;
        final double z = target.zCoord - from.zCoord;

        final double theta = Math.sqrt(x * x + z * z);

        final float yaw = (float) (Math.atan2(z, x) * 180.0 / Math.PI - 90.0);
        final float pitch = (float) (-(Math.atan2(y, theta) * 180.0 / Math.PI));

        return new float[]{
                yaw,
                pitch
        };
    }

    public static float[] getHvhRotations(final Entity entity, final double predictionTicks) {
        final Vec3 eyes = getPredictedEyes(predictionTicks);
        final AxisAlignedBB box = getPredictedBox(entity, predictionTicks).contract(HVH_INSET, HVH_INSET, HVH_INSET);

        return getRotationsToVector(eyes, getClosestPoint(eyes, box));
    }

    public static float[] getReflectionRotations(final Entity entity, final float[] currentRotation, final int samples, final int lookahead, final double reach) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        return searchReflection(samples, () -> getBoxPoint(
                entity,
                0.15 + random.nextDouble() * 0.7,
                0.1 + random.nextDouble() * 0.8,
                0.15 + random.nextDouble() * 0.7
        ), rotation -> scoreReflection(entity, rotation, currentRotation, lookahead, reach));
    }

    public static float[] reflectionRotation(final BlockPos pos, final EnumFacing facing, final float[] currentRotation, final int samples, final int lookahead, final double reach) {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        final Vec3i direction = facing.getDirectionVec();
        return searchReflection(samples, () -> new Vec3(
                pos.getX() + (direction.getX() == 0 ? 0.1 + random.nextDouble() * 0.8 : direction.getX() > 0 ? 1.0 : 0.0),
                pos.getY() + (direction.getY() == 0 ? 0.1 + random.nextDouble() * 0.8 : direction.getY() > 0 ? 1.0 : 0.0),
                pos.getZ() + (direction.getZ() == 0 ? 0.1 + random.nextDouble() * 0.8 : direction.getZ() > 0 ? 1.0 : 0.0)
        ), rotation -> scoreBlockReflection(rotation, currentRotation, pos, facing, lookahead, reach));
    }

    private static float[] searchReflection(final int samples, final Supplier<Vec3> pointSupplier, final java.util.function.Function<float[], Double> scorer) {
        float[] best = null;
        double bestScore = Double.MAX_VALUE;

        for (int i = 0; i < samples; i++) {
            final float[] rotation = getRotationsToVector(pointSupplier.get());
            final double score = scorer.apply(rotation);

            if (score < bestScore) {
                bestScore = score;
                best = rotation;
            }
        }

        return best;
    }

    private static double scoreBlockReflection(final float[] rotation, final float[] currentRotation, final BlockPos pos, final EnumFacing facing, final int lookahead, final double reach) {
        AxisAlignedBB box = mc.theWorld.getBlockState(pos).getBlock().getSelectedBoundingBox(mc.theWorld, pos);
        if (box == null) {
            box = new AxisAlignedBB(pos, pos.add(1, 1, 1));
        }

        final Vec3 direction = mc.thePlayer.getVectorForRotation(rotation[1], rotation[0]);
        double centerOffset = 0.0;

        for (int tick = 0; tick <= lookahead; tick++) {
            final Vec3 eyes = getPredictedEyes(tick);
            final Vec3 end = eyes.addVector(direction.xCoord * reach, direction.yCoord * reach, direction.zCoord * reach);
            final MovingObjectPosition hit = box.calculateIntercept(eyes, end);

            if (hit == null || hit.sideHit != facing) {
                return Double.MAX_VALUE;
            }

            centerOffset += getFaceCenterOffset(hit.hitVec, box, facing);
        }

        final double yawDelta = Math.abs(MathHelper.wrapAngleTo180_float(rotation[0] - currentRotation[0]));
        final double pitchDelta = Math.abs(rotation[1] - currentRotation[1]);

        return (centerOffset / (lookahead + 1)) * REFLECTION_CENTER_WEIGHT + (yawDelta + pitchDelta) * REFLECTION_ANGLE_WEIGHT;
    }

    private static double getFaceCenterOffset(final Vec3 point, final AxisAlignedBB box, final EnumFacing facing) {
        final Vec3i direction = facing.getDirectionVec();
        double sum = 0.0;
        int axes = 0;

        if (direction.getX() == 0) {
            final double half = (box.maxX - box.minX) / 2.0;
            sum += Math.abs(point.xCoord - (box.minX + half)) / half;
            axes++;
        }

        if (direction.getY() == 0) {
            final double half = (box.maxY - box.minY) / 2.0;
            sum += Math.abs(point.yCoord - (box.minY + half)) / half;
            axes++;
        }

        if (direction.getZ() == 0) {
            final double half = (box.maxZ - box.minZ) / 2.0;
            sum += Math.abs(point.zCoord - (box.minZ + half)) / half;
            axes++;
        }

        return sum / axes;
    }

    private static double scoreReflection(final Entity entity, final float[] rotation, final float[] currentRotation, final int lookahead, final double reach) {
        final Vec3 direction = mc.thePlayer.getVectorForRotation(rotation[1], rotation[0]);
        double centerOffset = 0.0;

        for (int tick = 0; tick <= lookahead; tick++) {
            final Vec3 eyes = getPredictedEyes(tick);
            final AxisAlignedBB box = getPredictedBox(entity, tick);
            final Vec3 end = eyes.addVector(direction.xCoord * reach, direction.yCoord * reach, direction.zCoord * reach);
            final MovingObjectPosition hit = box.calculateIntercept(eyes, end);

            if (hit == null) {
                return Double.MAX_VALUE;
            }

            centerOffset += getCenterOffset(hit.hitVec, box);
        }

        final double yawDelta = Math.abs(MathHelper.wrapAngleTo180_float(rotation[0] - currentRotation[0]));
        final double pitchDelta = Math.abs(rotation[1] - currentRotation[1]);

        return (centerOffset / (lookahead + 1)) * REFLECTION_CENTER_WEIGHT + (yawDelta + pitchDelta) * REFLECTION_ANGLE_WEIGHT;
    }

    private static double getCenterOffset(final Vec3 point, final AxisAlignedBB box) {
        final double halfX = (box.maxX - box.minX) / 2.0;
        final double halfY = (box.maxY - box.minY) / 2.0;
        final double halfZ = (box.maxZ - box.minZ) / 2.0;

        final double x = Math.abs(point.xCoord - (box.minX + halfX)) / halfX;
        final double y = Math.abs(point.yCoord - (box.minY + halfY)) / halfY;
        final double z = Math.abs(point.zCoord - (box.minZ + halfZ)) / halfZ;

        return (x + y + z) / 3.0;
    }

    public static Vector2f calculate(final Vector3d from, final Vector3d to) {
        final Vector3d diff = to.subtract(from);
        final double distance = Math.hypot(diff.getX(), diff.getZ());
        final float yaw = (float) (MathHelper.atan2(diff.getZ(), diff.getX())
                * MathUtils.TO_DEGREES) - 90.0F;
        final float pitch = (float) (-(MathHelper.atan2(diff.getY(), distance)
                * MathUtils.TO_DEGREES));
        return new Vector2f(yaw, pitch);
    }


    public static Vector2f calculate(final Vector3d to) {
        return calculate(mc.thePlayer.getCustomPositionVector().add(0, mc.thePlayer.getEyeHeight(), 0), to);
    }

    public static Vector2f calculate(final Entity entity) {
        return calculate(entity.getCustomPositionVector().add(0, Math.max(0, Math.min(mc.thePlayer.posY - entity.posY +
                mc.thePlayer.getEyeHeight(), (entity.getEntityBoundingBox().maxY - entity.getEntityBoundingBox().minY) * 0.9)), 0));
    }

    public static float[] calculate(Vec3 to) {
        return getRotationsToVector(to);
    }

    public static float[] calculate(Vec3 position, EnumFacing enumFacing) {
        double x = position.xCoord + 0.5D + enumFacing.getDirectionVec().getX() * 0.5D;
        double y = position.yCoord + 0.5D + enumFacing.getDirectionVec().getY() * 0.5D;
        double z = position.zCoord + 0.5D + enumFacing.getDirectionVec().getZ() * 0.5D;
        return getRotationsToVector(new Vec3(x, y, z));
    }


    public static float[] applySensitivityPatch(final float[] rotation) {
        final float[] previousRotation = mc.thePlayer.getPreviousRotation();
        final float mouseSensitivity = (float) (mc.gameSettings.mouseSensitivity * (1 + Math.random() / 10000000) * 0.6F + 0.2F);
        final double multiplier = mouseSensitivity * mouseSensitivity * mouseSensitivity * 8.0F * 0.15D;
        final float yaw = previousRotation[0] + (float) (Math.round((rotation[0] - previousRotation[0]) / multiplier) * multiplier);
        final float pitch = previousRotation[1] + (float) (Math.round((rotation[1] - previousRotation[1]) / multiplier) * multiplier);
        return new float[]{yaw, MathHelper.clamp_float(pitch, -90, 90)};
    }

    public static float[] applySensitivityPatch(final float[] rotation, final float[] previousRotation) {
        final float mouseSensitivity = (float) (mc.gameSettings.mouseSensitivity * (1 + Math.random() / 10000000) * 0.6F + 0.2F);
        final double multiplier = mouseSensitivity * mouseSensitivity * mouseSensitivity * 8.0F * 0.15D;
        final float yaw = previousRotation[0] + (float) (Math.round((rotation[0] - previousRotation[0]) / multiplier) * multiplier);
        final float pitch = previousRotation[1] + (float) (Math.round((rotation[1] - previousRotation[1]) / multiplier) * multiplier);
        return new float[]{yaw, MathHelper.clamp_float(pitch, -90, 90)};
    }

    public static float[] resetRotation(final float[] rotation) {
        if (rotation == null) {
            return null;
        }

        final float yaw = rotation[0] + MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw - rotation[0]);
        final float pitch = mc.thePlayer.rotationPitch;
        return new float[]{yaw, pitch};
    }

    private static float curveBiasStart = randomBias();
    private static float curveBiasEnd = curveBiasStart * 0.6f;

    private static float randomBias() {
        final ThreadLocalRandom random = ThreadLocalRandom.current();
        final double magnitude = 0.06 + random.nextDouble() * 0.1;
        return (float) (random.nextBoolean() ? magnitude : -magnitude);
    }

    private static void rerollCurve() {
        curveBiasStart = randomBias();
        curveBiasEnd = curveBiasStart * (0.4f + ThreadLocalRandom.current().nextFloat() * 0.4f);
    }

    private static double[] cubicBezier(final double t, final double[] p1, final double[] p2, final double[] p3) {
        final double u = 1.0 - t;
        final double a = 3.0 * u * u * t;
        final double b = 3.0 * u * t * t;
        final double c = t * t * t;

        return new double[]{
                a * p1[0] + b * p2[0] + c * p3[0],
                a * p1[1] + b * p2[1] + c * p3[1]
        };
    }

    public static float[] smooth(final float[] targetRotation, final double speed) {
        return smooth(RotationComponent.lastRotations, targetRotation, speed);
    }

    public static float[] smooth(final float[] lastRotation, final float[] targetRotation, final double speed) {
        float yaw = targetRotation[0];
        float pitch = targetRotation[1];
        final float lastYaw = lastRotation[0];
        final float lastPitch = lastRotation[1];

        if (speed != 0) {
            float[] move = move(targetRotation, speed);

            yaw = lastYaw + move[0];
            pitch = lastPitch + move[1];

            for (int i = 1; i <= (int) (Minecraft.getDebugFPS() / 20f + Math.random() * 10); ++i) {

                if (Math.abs(move[0]) + Math.abs(move[1]) > 0.0001) {
                    yaw += (Math.random() - 0.5) / 1000;
                    pitch -= Math.random() / 200;
                }

                final float[] rotations = new float[]{yaw, pitch};
                final float[] fixedRotations = RotationUtils.applySensitivityPatch(rotations);

                yaw = fixedRotations[0];
                pitch = Math.max(-90, Math.min(90, fixedRotations[1]));
            }
        }

        return new float[]{yaw, pitch};
    }

    public static float[] move(final float[] targetRotation, final double speed) {
        return move(RotationComponent.lastRotations, targetRotation, speed);
    }

    public static float[] move(final float[] lastRotation, final float[] targetRotation, final double speed) {
        if (speed == 0) {
            return new float[]{0, 0};
        }

        final double deltaYaw = MathHelper.wrapAngleTo180_float(targetRotation[0] - lastRotation[0]);
        final double deltaPitch = targetRotation[1] - lastRotation[1];
        final double distance = Math.sqrt(deltaYaw * deltaYaw + deltaPitch * deltaPitch);

        final double stepSpeed = speed * (1.0 + (ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0) * 0.08);

        if (distance < 0.0001 || distance <= stepSpeed) {
            rerollCurve();
            return new float[]{(float) deltaYaw, (float) deltaPitch};
        }

        final double perpYaw = -deltaPitch / distance;
        final double perpPitch = deltaYaw / distance;

        final double[] control1 = {
                deltaYaw * 0.33 + perpYaw * distance * curveBiasStart,
                deltaPitch * 0.33 + perpPitch * distance * curveBiasStart
        };
        final double[] control2 = {
                deltaYaw * 0.66 + perpYaw * distance * curveBiasEnd,
                deltaPitch * 0.66 + perpPitch * distance * curveBiasEnd
        };
        final double[] end = {deltaYaw, deltaPitch};

        final double[] point = cubicBezier(stepSpeed / distance, control1, control2, end);
        final double magnitude = Math.sqrt(point[0] * point[0] + point[1] * point[1]);

        if (magnitude > stepSpeed) {
            final double scale = stepSpeed / magnitude;
            point[0] *= scale;
            point[1] *= scale;
        }

        return new float[]{(float) point[0], (float) point[1]};
    }

    public static float getMovementYaw() {
        if (mc.thePlayer == null) {
            return 0.0f;
        }
        float yaw = mc.thePlayer.rotationYaw;
        boolean forward = mc.gameSettings.keyBindForward.isKeyDown();
        boolean back = mc.gameSettings.keyBindBack.isKeyDown();
        boolean left = mc.gameSettings.keyBindLeft.isKeyDown();
        boolean right = mc.gameSettings.keyBindRight.isKeyDown();
        float result = 0.0f;
        if (forward) {
            result = left && !right ? -45.0f : (right && !left ? 45.0f : 0.0f);
        } else if (back) {
            result = left && !right ? -135.0f : (right && !left ? 135.0f : 180.0f);
        } else if (left && !right) {
            result = -90.0f;
        } else if (right && !left) {
            result = 90.0f;
        }
        float direction = yaw + result;
        direction = (direction % 360.0f + 360.0f) % 360.0f;
        return direction;
    }
}