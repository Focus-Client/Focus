package unlegit.focus.modules.impl.movement.speed.impl;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.WaterWalkModule;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.GameTimerUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class RewoundSpeedMode extends SpeedMode {

    // ncp speed mode but faster cuz rewound config

    private static final double BASE_SPEED = 0.2873D;
    private static final double HOP_FACTOR = 2.08D;
    private static final double SLOPE_BOOST = 0.67D;
    private static final double BUNNY_FRICTION = 159.9D;
    private static final double HACC_LIMIT = 1.44D; // rewound dev leaked ts to me
    private static final int HACC_WINDOW = 30;
    private static final float JUMP_MOTION = 0.42F;
    private static final double CEILING_CHECK_HEIGHT = 4.0D;
    private static final double[] SURFACE_CHECK_OFFSETS = {0.0D, -0.5D, -1.0D};

    private int stage;
    private double moveSpeed;
    private double lastDist;
    private int haccCount;
    private double haccSum;
    private boolean timerModified;

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;
        if (mc.theWorld == null) return;

        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) {
            if (!instance().rewoundFlightActive()) {
                releaseTimer();
            }
            return;
        }

        if (Focus.INSTANCE.getModuleManager().getModule(WaterWalkModule.class).isEnabled() && PlayerUtils.onLiquid()) {
            return;
        }

        if (!mc.gameSettings.keyBindJump.isKeyDown() && ScaffoldModule.towerMode.getValue() != ScaffoldModule.TowerMode.NONE || !Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) {
            applyGravity();
        }

        updateTimer();

        double base = getBaseMoveSpeed();

        stage++;
        switch (stage) {
            case 1: {
                lastDist = 0.0D;
                float motionY = JUMP_MOTION;
                if (mc.thePlayer.moveForward == 0.0F && mc.thePlayer.moveStrafing == 0.0F || !mc.thePlayer.onGround)
                    break;
                if (mc.thePlayer.isPotionActive(Potion.jump)) {
                    motionY += (float) (mc.thePlayer.getActivePotionEffect(Potion.jump).getAmplifier() + 1) * 0.101F;
                }
                mc.thePlayer.motionY = motionY;
                moveSpeed = base * HOP_FACTOR;
                break;
            }
            case 2: {
                moveSpeed = lastDist - SLOPE_BOOST * (lastDist - base);
                break;
            }
            default: {
                if ((!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(0.0D, mc.thePlayer.motionY, 0.0D)).isEmpty() || mc.thePlayer.isCollidedVertically) && stage > 0) {
                    stage = 0;
                }
                moveSpeed = lastDist - lastDist / BUNNY_FRICTION;
            }
        }

        moveSpeed = Math.max(moveSpeed, base);
        moveSpeed = Math.min(moveSpeed, haccCeiling(base));
        event.setSpeed(moveSpeed);
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null) return;
        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) return;
        if (Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) return;

        if (event.getPosY() % 0.015625D == 0.0D) {
            event.setPosY(event.getPosY() + 5.3424E-4D);
            event.setOnGround(false);
        }
        if (mc.thePlayer.motionY > 0.3D) {
            event.setOnGround(true);
        }
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        if (mc.thePlayer == null) return;
        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) return;
        if (Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) return;

        double xDist = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double zDist = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        lastDist = Math.sqrt(xDist * xDist + zDist * zDist);

        if (lastDist > 0.0D) {
            haccSum += Math.clamp(lastDist / getBaseMoveSpeed(), 1.0D, 10.0D);
            haccCount++;
            if (haccCount > HACC_WINDOW) {
                haccCount = 0;
                haccSum = 0.0D;
            }
        }
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        final Packet<?> packet = event.getPacket();

        if (packet instanceof S12PacketEntityVelocity wrapper) {
            if (wrapper.getEntityID() == mc.thePlayer.getEntityId()) {
                moveSpeed += Math.hypot(wrapper.getMotionX() / 8000.0D, wrapper.getMotionZ() / 8000.0D);
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        resetState();
    }

    private void resetState() {
        stage = 0;
        moveSpeed = 0.0D;
        lastDist = 0.0D;
        haccCount = 0;
        haccSum = 0.0D;
        timerModified = false;
        if (!instance().rewoundFlightActive()) {
            GameTimerUtils.set(1.0F);
        }
    }

    private void updateTimer() {
        if (mc.thePlayer.offGroundTicks >= 3) {
            float timer = 1.6F;
            GameTimerUtils.set(timer);
            timerModified = timer != 1.0F;
        } else {
            GameTimerUtils.set(1.0F);
            timerModified = false;
        }
    }

    private void releaseTimer() {
        if (!timerModified) return;
        GameTimerUtils.set(1.0F);
        timerModified = false;
    }

    private boolean isOnSlabOrStairs() {
        for (double offset : SURFACE_CHECK_OFFSETS) {
            Block block = PlayerUtils.blockRelativeToPlayer(0.0D, offset, 0.0D);
            if (block instanceof BlockSlab || block instanceof BlockStairs) {
                return true;
            }
        }
        return false;
    }

    private boolean hasCeiling() {
        AxisAlignedBB box = mc.thePlayer.getEntityBoundingBox();
        AxisAlignedBB above = new AxisAlignedBB(box.minX, box.maxY, box.minZ, box.maxX, box.maxY + CEILING_CHECK_HEIGHT, box.maxZ);
        return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, above).isEmpty();
    }

    private boolean canLowHop() {
        return !isOnSlabOrStairs() && !hasCeiling();
    }

    private void applyGravity() {
        if (!canLowHop()) return;

        switch (mc.thePlayer.offGroundTicks) {
            case 3:
                mc.thePlayer.motionY -= 0.0025;
                break;
            case 4:
                mc.thePlayer.motionY -= 0.04;
                break;
            case 5:
                mc.thePlayer.motionY -= 0.1905189780583944;
                break;
            case 6:
                mc.thePlayer.motionY += 0.1;
        }
    }

    private double haccCeiling(double base) {
        double allowedRatio = HACC_LIMIT * (haccCount + 1) - haccSum;
        return Math.max(base, allowedRatio * base);
    }

    private double getBaseMoveSpeed() {
        double base = BASE_SPEED;
        if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            base *= 1.0D + 0.2D * (mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1);
        }
        return base;
    }
}