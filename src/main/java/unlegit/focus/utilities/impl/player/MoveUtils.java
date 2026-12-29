package unlegit.focus.utilities.impl.player;

import net.minecraft.block.BlockAir;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovementInput;
import unlegit.focus.Focus;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.NoSlowModule;
import unlegit.focus.utilities.Utility;

public class MoveUtils extends Utility {

    public static void stop() {
        mc.thePlayer.motionX = 0.0;
        mc.thePlayer.motionZ = 0.0;
    }

    private static final int[][] DIRECTIONS = {
            {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}
    };

    public static void fixMovement(final MoveEvent event, final float yaw) {
        final float forward = event.getForward();
        final float strafe = event.getStrafe();

        if (forward == 0 && strafe == 0) {
            return;
        }

        final float realRadians = mc.thePlayer.rotationYaw * (float) Math.PI / 180.0F;
        final float realSin = MathHelper.sin(realRadians);
        final float realCos = MathHelper.cos(realRadians);

        final float fakeRadians = yaw * (float) Math.PI / 180.0F;
        final float fakeSin = MathHelper.sin(fakeRadians);
        final float fakeCos = MathHelper.cos(fakeRadians);

        final float targetScale = normalizer(forward, strafe);
        final double targetX = (strafe * targetScale) * realCos - (forward * targetScale) * realSin;
        final double targetZ = (forward * targetScale) * realCos + (strafe * targetScale) * realSin;

        final float magnitude = Math.max(Math.abs(forward), Math.abs(strafe));

        float bestForward = 0;
        float bestStrafe = 0;
        double bestError = Double.MAX_VALUE;

        for (final int[] direction : DIRECTIONS) {
            final float candidateForward = direction[0] * magnitude;
            final float candidateStrafe = direction[1] * magnitude;
            final float scale = normalizer(candidateForward, candidateStrafe);

            final double x = (candidateStrafe * scale) * fakeCos - (candidateForward * scale) * fakeSin;
            final double z = (candidateForward * scale) * fakeCos + (candidateStrafe * scale) * fakeSin;

            final double dx = x - targetX;
            final double dz = z - targetZ;
            final double error = dx * dx + dz * dz;

            if (error < bestError) {
                bestError = error;
                bestForward = candidateForward;
                bestStrafe = candidateStrafe;
            }
        }

        event.setForward(bestForward);
        event.setStrafe(bestStrafe);
    }

    public static void fixMovementExact(final MoveEvent event, final float yaw) {
        final float forward = event.getForward();
        final float strafe = event.getStrafe();

        if (forward == 0 && strafe == 0) {
            return;
        }

        final float realRadians = mc.thePlayer.rotationYaw * (float) Math.PI / 180.0F;
        final float realSin = MathHelper.sin(realRadians);
        final float realCos = MathHelper.cos(realRadians);

        final float fakeRadians = yaw * (float) Math.PI / 180.0F;
        final float fakeSin = MathHelper.sin(fakeRadians);
        final float fakeCos = MathHelper.cos(fakeRadians);

        final float scale = normalizer(forward, strafe);
        final double x = (strafe * scale) * realCos - (forward * scale) * realSin;
        final double z = (forward * scale) * realCos + (strafe * scale) * realSin;

        event.setForward((float) (z * fakeCos - x * fakeSin));
        event.setStrafe((float) (x * fakeCos + z * fakeSin));
    }

    private static float normalizer(final float forward, final float strafe) {
        final float length = MathHelper.sqrt_float(strafe * strafe + forward * forward);
        return length < 1.0F ? 1.0F : 1.0F / length;
    }

    public static double direction() {
        return direction(mc.thePlayer.movementYaw, mc.thePlayer.moveForward, mc.thePlayer.moveStrafing);
    }

    public static double direction(float rotationYaw, double moveForward, double moveStrafing) {
        if (moveForward < 0) {
            rotationYaw += 180.0F;
        }

        float forward = 1.0F;

        if (moveForward < 0) {
            forward = -0.5F;
        } else if (moveForward > 0) {
            forward = 0.5F;
        }

        if (moveStrafing > 0) {
            rotationYaw -= 90.0F * forward;
        }

        if (moveStrafing < 0) {
            rotationYaw += 90.0F * forward;
        }

        return Math.toRadians(rotationYaw);
    }

    public static boolean isMoving() {
        return mc.thePlayer.movementInput.moveForward != 0.0F || mc.thePlayer.movementInput.moveStrafe != 0.0F;
    }

    public static boolean isOnGround() {
        return mc.thePlayer.onGround && mc.thePlayer.isCollidedVertically;
    }

    public static double speed() {
        return Math.sqrt(mc.thePlayer.motionX * mc.thePlayer.motionX + mc.thePlayer.motionZ * mc.thePlayer.motionZ);
    }

    public static double getBPS() {
        double deltaX = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double deltaZ = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;

        return Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) * 20.0 * mc.timer.timerSpeed;
    }

    public static void setSpeed(double moveSpeed, float yaw, double strafe, double forward) {
        if (forward != 0.0D) {
            if (strafe > 0.0D) {
                yaw += (forward > 0.0D ? -45 : 45);
            } else if (strafe < 0.0D) {
                yaw += (forward > 0.0D ? 45 : -45);
            }

            strafe = 0.0D;
            forward = forward > 0.0D ? 1.0D : -1.0D;
        }

        if (strafe > 0.0D) {
            strafe = 1.0D;
        } else if (strafe < 0.0D) {
            strafe = -1.0D;
        }

        double mx = Math.cos(Math.toRadians(yaw + 90.0F));
        double mz = Math.sin(Math.toRadians(yaw + 90.0F));
        mc.thePlayer.motionX = forward * moveSpeed * mx + strafe * moveSpeed * mz;
        mc.thePlayer.motionZ = forward * moveSpeed * mz - strafe * moveSpeed * mx;
    }

    public static void strafe() {
        strafe(speed());
    }

    public static void strafe(double speed) {
        if (!isMoving()) {
            return;
        }

        final double yaw = direction();
        mc.thePlayer.motionX = -Math.sin(yaw) * speed;
        mc.thePlayer.motionZ = Math.cos(yaw) * speed;
    }

    private static boolean isMovingEnoughForSprint() {
        MovementInput movementInput = mc.thePlayer.movementInput;
        return movementInput.moveForward > 0.8F || movementInput.moveForward < -0.8F ||
                movementInput.moveStrafe > 0.8F || movementInput.moveStrafe < -0.8F;
    }

    public static boolean canOmniSprint() {
        final EntityPlayerSP player = mc.thePlayer;
        boolean noSlowUniversal = NoSlowModule.canSprintCancel() && player.isUsingItem();
        boolean moving = noSlowUniversal ? isMoving() : isMovingEnoughForSprint();
        boolean usingAllowed = !player.isUsingItem() || noSlowUniversal;
        return (moving && !player.isCollidedHorizontally && (player.getFoodStats().getFoodLevel() > 6 || player.capabilities.allowFlying || noSlowUniversal) && !player.isSneaking() && usingAllowed && !player.isPotionActive(Potion.moveSlowdown.id) && !player.isPotionActive(Potion.blindness));
    }

    public static boolean isStraight() {
        boolean forward = mc.gameSettings.keyBindForward.isKeyDown();
        boolean back = mc.gameSettings.keyBindBack.isKeyDown();
        boolean left = mc.gameSettings.keyBindLeft.isKeyDown();
        boolean right = mc.gameSettings.keyBindRight.isKeyDown();
        return forward != back && left == right;
    }

    public static boolean enoughMovementForSprinting() {
        return Math.abs(mc.thePlayer.moveForward) >= 0.8F || Math.abs(mc.thePlayer.moveStrafing) >= 0.8F;
    }

    public static double getBaseMoveSpeed() {
        double baseSpeed = 0.2873;
        if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            baseSpeed *= 1.0 + 0.16 * (mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1);
        }
        return baseSpeed;
    }

    public static double findGround(EntityPlayer player) {
        return findGroundB(player).getY();
    }

    public static BlockPos findGroundB(EntityPlayer player) {
        for (int i = 0; i < 50; i++) {
            BlockPos pos = new BlockPos(player.getPositionVector().floor().subtract(0, i, 0));
            if (!(mc.theWorld.getBlockState(pos).getBlock() instanceof BlockAir)) {
                return pos;
            }
        }

        return BlockPos.ORIGIN;
    }

    public static boolean isMovingMotion(EntityLivingBase player) {
        return player != null && getSpeedPosBased(player) != 0;
    }

    public static double getSpeedPosBased(EntityLivingBase player) {
        double motionX = player.posX - player.prevPosX;
        double motionZ = player.posZ - player.prevPosZ;

        return Math.sqrt(motionX * motionX + motionZ * motionZ);
    }

    public static double speedPotionAmp(final double amp) {
        return mc.thePlayer.isPotionActive(Potion.moveSpeed) ? ((mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1) * amp) : 0;
    }

    public static boolean canJump() {
        if (!MoveUtils.isMoving()) return false;

        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) return false;

        if (!mc.thePlayer.onGround) return false;

        if (mc.gameSettings.keyBindJump.isKeyDown()) return false;

        if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) return false;

        return mc.theWorld.getBlockState(mc.thePlayer.getPosition()).getBlock() != Blocks.web;
    }

    public static double predictedMotion(final double motion, final int ticks) {
        if (ticks == 0) return motion;
        double predicted = motion;

        for (int i = 0; i < ticks; i++) {
            predicted = (predicted - 0.08) * 0.98F;
        }

        return predicted;
    }
}