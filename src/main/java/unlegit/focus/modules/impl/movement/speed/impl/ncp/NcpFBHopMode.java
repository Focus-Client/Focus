package unlegit.focus.modules.impl.movement.speed.impl.ncp;

import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class NcpFBHopMode extends NcpSubMode {

    private int level = 1;
    private double moveSpeed = 0.2873D;
    private double lastDist;
    private int timerDelay;

    @Override
    public void reset() {
        level = mc.thePlayer != null && mc.theWorld != null
                && (!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(0.0D, mc.thePlayer.motionY, 0.0D)).isEmpty() || mc.thePlayer.isCollidedVertically)
                ? 1 : 4;
        moveSpeed = 0.2873D;
        lastDist = 0.0D;
        timerDelay = 0;
        setTimer(1.0F);
    }

    @Override
    public void onPreMotion(PreMotionEvent event) {
        double xDist = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double zDist = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        lastDist = Math.sqrt(xDist * xDist + zDist * zDist);
    }

    @Override
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        boolean timerTick = false;

        ++timerDelay;
        timerDelay %= 5;

        if (timerDelay != 0) {
            setTimer(1.0F);
        } else if (MoveUtils.isMoving()) {
            setTimer(1.3F);
            timerTick = true;
        }

        if (mc.thePlayer.onGround && MoveUtils.isMoving()) {
            level = 2;
        }

        if (round(mc.thePlayer.posY - (double) ((int) mc.thePlayer.posY)) == round(0.138D)) {
            mc.thePlayer.motionY -= 0.08D;
            mc.thePlayer.motionY -= 0.09316090325960147D;
            mc.thePlayer.setPosition(mc.thePlayer.posX, mc.thePlayer.posY - 0.09316090325960147D, mc.thePlayer.posZ);
        }

        if (level == 1 && (mc.thePlayer.moveForward != 0.0F || mc.thePlayer.moveStrafing != 0.0F)) {
            level = 2;
            moveSpeed = 1.35D * getBaseMoveSpeed() - 0.01D;
        } else if (level == 2) {
            level = 3;
            mc.thePlayer.motionY = 0.399399995803833D;
            moveSpeed *= 2.149D;
        } else if (level == 3) {
            level = 4;
            double difference = 0.66D * (lastDist - getBaseMoveSpeed());
            moveSpeed = lastDist - difference;
        } else {
            if (!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(0.0D, mc.thePlayer.motionY, 0.0D)).isEmpty() || mc.thePlayer.isCollidedVertically) {
                level = 1;
            }

            moveSpeed = lastDist - lastDist / 159.0D;
        }

        moveSpeed = Math.max(moveSpeed, getBaseMoveSpeed());

        float forward = mc.thePlayer.movementInput.moveForward;
        float strafe = mc.thePlayer.movementInput.moveStrafe;
        float yaw = mc.thePlayer.rotationYaw;

        if (forward == 0.0F && strafe == 0.0F) {
            mc.thePlayer.motionX = 0.0D;
            mc.thePlayer.motionZ = 0.0D;
        } else if (forward != 0.0F) {
            if (strafe >= 1.0F) {
                yaw += (float) (forward > 0.0F ? -45 : 45);
                strafe = 0.0F;
            } else if (strafe <= -1.0F) {
                yaw += (float) (forward > 0.0F ? 45 : -45);
                strafe = 0.0F;
            }

            if (forward > 0.0F) {
                forward = 1.0F;
            } else if (forward < 0.0F) {
                forward = -1.0F;
            }
        }

        double mx = Math.cos(Math.toRadians(yaw + 90.0F));
        double mz = Math.sin(Math.toRadians(yaw + 90.0F));
        double motionX = (double) forward * moveSpeed * mx + (double) strafe * moveSpeed * mz;
        double motionZ = (double) forward * moveSpeed * mz - (double) strafe * moveSpeed * mx;

        if (timerTick) {
            motionX *= 1.0199999809265137D;
            motionZ *= 1.0199999809265137D;
        }

        mc.thePlayer.motionX = motionX;
        mc.thePlayer.motionZ = motionZ;

        mc.thePlayer.stepHeight = 0.6F;

        if (forward == 0.0F && strafe == 0.0F) {
            mc.thePlayer.motionX = 0.0D;
            mc.thePlayer.motionZ = 0.0D;
        }

        event.setCancelled(true);
    }

    private static double round(double value) {
        BigDecimal bigDecimal = new BigDecimal(value);
        bigDecimal = bigDecimal.setScale(3, RoundingMode.HALF_UP);
        return bigDecimal.doubleValue();
    }
}
