package unlegit.focus.modules.impl.player.nofall.impl;

import net.minecraft.init.Items;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.player.InventoryUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

public class ClutchNoFallMode extends NoFallMode {

    private ClutchState state = ClutchState.IDLE;
    private BlockPos landingPos;
    private BlockPos waterPos;
    private final TimerUtils stateTimer = new TimerUtils();
    private final TimerUtils placeTimer = new TimerUtils();
    private int waterSlot = -1;
    private int bucketSlot = -1;
    private boolean clicking;
    private float[] rotations;

    private enum ClutchState {
        IDLE,
        PREDICT,
        ROTATE,
        PLACE,
        WAIT_LAND,
        PICKUP
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) {
            return;
        }

        switch (state) {
            case IDLE:
                if (mc.thePlayer.onGround || mc.thePlayer.motionY >= 0.0 || mc.thePlayer.fallDistance < 2.0f) {
                    return;
                }

                waterSlot = InventoryUtils.getItemSlot(Items.water_bucket);
                if (waterSlot == -1) {
                    return;
                }

                state = ClutchState.PREDICT;
                stateTimer.reset();
                break;
            case PREDICT:
                landingPos = predictLandingPos();
                if (landingPos == null) {
                    return;
                }

                double distance = mc.thePlayer.posY - landingPos.getY();
                if (distance < 8.0 && distance > 3.0) {
                    state = ClutchState.ROTATE;
                    stateTimer.reset();
                } else if (stateTimer.hasTimeElapsed(50)) {
                    state = ClutchState.IDLE;
                }
                break;
            case ROTATE:
                SlotUtils.swap(waterSlot, false);
                RotationComponent.setRotations(new float[]{mc.thePlayer.rotationYaw, 90.0f}, 5.0, RotationComponent.MoveFix.SILENT);
                if (Math.abs(mc.thePlayer.rotationPitch - 90.0f) < 15.0f || stateTimer.hasTimeElapsed(200)) {
                    rotations = new float[]{mc.thePlayer.rotationYaw, 90.0f};
                    state = ClutchState.PLACE;
                    stateTimer.reset();
                }
                break;
            case PLACE:
                RotationComponent.setRotations(rotations, 10.0, RotationComponent.MoveFix.SILENT);
                SlotUtils.swap(waterSlot, false);
                rightClick();
                waterPos = new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY - 1.0, mc.thePlayer.posZ);
                placeTimer.reset();
                state = ClutchState.WAIT_LAND;
                stateTimer.reset();
                break;
            case WAIT_LAND:
                if (mc.thePlayer.onGround || stateTimer.hasTimeElapsed(3000)) {
                    if (waterPos != null) {
                        bucketSlot = InventoryUtils.getItemSlot(Items.bucket);
                        if (bucketSlot != -1) {
                            state = ClutchState.PICKUP;
                            stateTimer.reset();
                        } else {
                            reset();
                        }
                    } else {
                        reset();
                    }
                }
                break;
            case PICKUP:
                if (waterPos == null) {
                    reset();
                } else if (mc.thePlayer.getDistance(waterPos.getX() + 0.5, waterPos.getY() + 0.5, waterPos.getZ() + 0.5) < 5.0) {
                    SlotUtils.swap(bucketSlot, false);
                    mc.thePlayer.inventory.currentItem = bucketSlot;
                    Vec3 target = new Vec3(waterPos.getX() + 0.5, waterPos.getY() + 0.5, waterPos.getZ() + 0.5);
                    rotations = RotationUtils.getRotationsToVector(target);
                    RotationComponent.setRotations(rotations, 10.0, RotationComponent.MoveFix.SILENT);
                    rightClick();
                    reset();
                } else {
                    reset();
                }
                break;
        }

    }

    private void rightClick() {
        clicking = true;
        mc.rightClickDelayTimer = 0;
        mc.rightClickMouse();
        clicking = false;
    }

    private BlockPos predictLandingPos() {
        double posX = mc.thePlayer.posX;
        double posY = mc.thePlayer.posY;
        double posZ = mc.thePlayer.posZ;
        double motionX = mc.thePlayer.motionX;
        double motionY = mc.thePlayer.motionY;
        double motionZ = mc.thePlayer.motionZ;
        AxisAlignedBB box = mc.thePlayer.getEntityBoundingBox();
        int ticks = 0;

        while (posY > 0.0 && ticks++ < 200) {
            float moveStrafe = mc.thePlayer.movementInput.moveStrafe;
            float moveForward = mc.thePlayer.movementInput.moveForward;
            float yaw = mc.thePlayer.rotationYaw;
            float f3 = moveStrafe * moveStrafe + moveForward * moveForward;
            if (f3 >= 1.0E-4f) {
                float f4 = MathHelper.sqrt_float(f3);
                if (f4 < 1.0f) {
                    f4 = 1.0f;
                }

                float f5 = 0.02f / f4;
                float f6 = moveStrafe * f5;
                float f7 = moveForward * f5;
                float sin = MathHelper.sin(yaw * (float) Math.PI / 180.0f);
                float cos = MathHelper.cos(yaw * (float) Math.PI / 180.0f);
                motionX += f6 * cos - f7 * sin;
                motionZ += f7 * cos + f6 * sin;
            }

            double d6 = motionY - 0.08;
            double d7 = d6 * 0.98f;
            double d8 = motionX * 0.91f;
            double d9 = motionZ * 0.91f;
            double d10 = d8;
            double d11 = d7;
            double d12 = d9;

            for (AxisAlignedBB collision : mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, box.addCoord(d10, 0.0, 0.0))) {
                d10 = collision.calculateXOffset(box, d10);
            }

            AxisAlignedBB boxX = box.offset(d10, 0.0, 0.0);
            posX += d10;
            double d13 = d11;

            for (AxisAlignedBB collision : mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, boxX.addCoord(0.0, d11, 0.0))) {
                d11 = collision.calculateYOffset(boxX, d11);
            }

            AxisAlignedBB boxY = boxX.offset(0.0, d11, 0.0);
            posY += d11;

            for (AxisAlignedBB collision : mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, boxY.addCoord(0.0, 0.0, d12))) {
                d12 = collision.calculateZOffset(boxY, d12);
            }

            box = boxY.offset(0.0, 0.0, d12);
            posZ += d12;
            if (d11 != d13 && d13 < 0.0) {
                return new BlockPos(posX, posY, posZ);
            }

            motionX = d10;
            motionY = d11;
            motionZ = d12;
        }

        return null;
    }

    private void reset() {
        state = ClutchState.IDLE;
        landingPos = null;
        waterPos = null;
        waterSlot = -1;
        bucketSlot = -1;
        stateTimer.reset();
        placeTimer.reset();
        rotations = null;
        clicking = false;
        SlotUtils.swapBack();
    }

    @Override
    public void onDisable() {
        reset();
    }
}
