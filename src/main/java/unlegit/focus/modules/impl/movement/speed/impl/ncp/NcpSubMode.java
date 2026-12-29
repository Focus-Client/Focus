package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.potion.Potion;
import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.utilities.impl.client.GameTimerUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public abstract class NcpSubMode extends SpeedMode {

    protected static final double WALK_SPEED = 0.221D;
    protected static final double MOD_SPRINTING = 1.3D;
    protected static final double MOD_SNEAK = 0.3D;
    protected static final double MOD_ICE = 2.5D;
    protected static final double MOD_WEB = 0.105D / WALK_SPEED;
    protected static final double MOD_SWIM = 0.115D / WALK_SPEED;
    protected static final double[] MOD_DEPTH_STRIDER = {
            1.0D,
            0.1645D / MOD_SWIM / WALK_SPEED,
            0.1995D / MOD_SWIM / WALK_SPEED,
            1.0D / MOD_SWIM
    };

    public int movingTicks;

    public void onStrafe(StrafeEvent event) {
    }

    public void onPreMotion(PreMotionEvent event) {
    }

    public void onJump(JumpEvent event) {
    }

    public void reset() {
    }

    public void onDisable() {
    }

    protected static void setTimer(float speed) {
        if (!SpeedModule.rewoundFlightActive()) {
            GameTimerUtils.set(speed);
        }
    }

    protected static double getSpeed() {
        return MoveUtils.speed();
    }

    protected static int getSpeedEffect() {
        return mc.thePlayer.isPotionActive(Potion.moveSpeed) ? mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1 : 0;
    }

    protected static double getBaseMoveSpeed() {
        double baseSpeed = 0.2873D;

        if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            int amplifier = mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier();
            baseSpeed *= 1.0D + 0.2D * (amplifier + 1);
        }

        return baseSpeed;
    }

    protected static void bop(double s) {
        double forward = mc.thePlayer.movementInput.moveForward;
        double strafe = mc.thePlayer.movementInput.moveStrafe;
        float yaw = mc.thePlayer.rotationYaw;

        if (forward == 0.0D && strafe == 0.0D) {
            mc.thePlayer.motionX = 0.0D;
            mc.thePlayer.motionZ = 0.0D;
            return;
        }

        if (forward != 0.0D) {
            if (strafe > 0.0D) {
                yaw += (float) (forward > 0.0D ? -45 : 45);
            } else if (strafe < 0.0D) {
                yaw += (float) (forward > 0.0D ? 45 : -45);
            }

            strafe = 0.0D;

            if (forward > 0.0D) {
                forward = 1.0D;
            } else if (forward < 0.0D) {
                forward = -1.0D;
            }
        }

        double rad = Math.toRadians(yaw + 90.0F);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        mc.thePlayer.motionX = forward * s * cos + strafe * s * sin;
        mc.thePlayer.motionZ = forward * s * sin - strafe * s * cos;
    }

    protected static double getAllowedHDist() {
        double horizontalDistance;
        boolean useBaseModifiers = false;

        if (mc.thePlayer.isInWeb) {
            horizontalDistance = MOD_WEB * WALK_SPEED;
        } else if (PlayerUtils.inLiquid()) {
            horizontalDistance = MOD_SWIM * WALK_SPEED;

            int depthStriderLevel = EnchantmentHelper.getDepthStriderModifier(mc.thePlayer);
            if (depthStriderLevel > 0) {
                if (depthStriderLevel > MOD_DEPTH_STRIDER.length - 1) {
                    depthStriderLevel = MOD_DEPTH_STRIDER.length - 1;
                }
                horizontalDistance *= MOD_DEPTH_STRIDER[depthStriderLevel];
                useBaseModifiers = true;
            }
        } else if (mc.thePlayer.isSneaking()) {
            horizontalDistance = MOD_SNEAK * WALK_SPEED;
        } else {
            horizontalDistance = WALK_SPEED;
            useBaseModifiers = true;
        }

        if (useBaseModifiers) {
            if (MoveUtils.enoughMovementForSprinting()) {
                horizontalDistance *= MOD_SPRINTING;
            }

            if (mc.thePlayer.isPotionActive(Potion.moveSpeed) && mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getDuration() > 0) {
                horizontalDistance *= 1 + 0.2D * (mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1);
            }

            if (mc.thePlayer.isPotionActive(Potion.moveSlowdown)) {
                horizontalDistance = 0.29D;
            }
        }

        return horizontalDistance;
    }
}
