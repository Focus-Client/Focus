package unlegit.focus.components.impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.util.MathHelper;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.update.OnLookEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public class RotationComponent {
    @Setter
    @Getter
    private static boolean active, smoothed;
    public static boolean overrideVisualRotations = false;
    public static float[] rotations, lastRotations = new float[]{0, 0}, targetRotations, lastServerRotations;
    private static double rotationSpeed;
    private static MoveFix correctMovement;
    private static float[] identity = new float[]{0, 0};
    private static float[] playerRotations = new float[]{0, 0};
    private static float[] serverRotations = new float[]{0, 0};
    private static final float[] visualRotations = new float[]{0, 0};

    private static float fixYaw(final float yaw) {
        if (yaw < 360.0f && yaw > -360.0f) {
            return yaw + 720.0f;
        }
        return yaw;
    }

    private static boolean isOverriding() {
        return active && rotations != null;
    }

    private static boolean fixesMovement() {
        return correctMovement == MoveFix.SILENT || correctMovement == MoveFix.STRICT;
    }

    private static float[] currentPlayerRotations() {
        return new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
    }

    private static boolean hasReachedPlayerRotations() {
        final float yawDelta = MathHelper.wrapAngleTo180_float(rotations[0] - mc.thePlayer.rotationYaw);
        final float pitchDelta = rotations[1] - mc.thePlayer.rotationPitch;
        return Math.abs(yawDelta) < 1 && Math.abs(pitchDelta) < 1;
    }

    public static void setRotations(final float[] rotations, final double rotationSpeed, final MoveFix correctMovement) {
        RotationComponent.targetRotations = new float[]{fixYaw(rotations[0]), rotations[1]};
        RotationComponent.rotationSpeed = rotationSpeed * 18;
        RotationComponent.correctMovement = correctMovement;
        active = true;

        smooth();
    }

    public static void setVisualRotations(final float[] rotations) {
        visualRotations[0] = rotations[0];
        visualRotations[1] = rotations[1];
        overrideVisualRotations = true;
    }

    private static void syncVisualRotations(final float yaw, final float pitch) {
        if (overrideVisualRotations) return;
        visualRotations[0] = yaw;
        visualRotations[1] = pitch;
    }

    private static void releaseVisualRotations() {
        overrideVisualRotations = false;
        visualRotations[0] = mc.thePlayer.rotationYaw;
        visualRotations[1] = mc.thePlayer.rotationPitch;
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onPreUpdate(PreUpdateEvent event) {
        if (!active || rotations == null || lastRotations == null || targetRotations == null || lastServerRotations == null) {
            identity = currentPlayerRotations();
            rotations = identity.clone();
            lastRotations = identity.clone();
            targetRotations = identity.clone();
            lastServerRotations = identity.clone();
        }

        if (active) {
            smooth();
        }
    }

    @EventLink(value = EventPriority.LOW)
    public void onMove(MoveEvent event) {
        if (isOverriding() && correctMovement == MoveFix.SILENT) {
            MoveUtils.fixMovement(event, rotations[0]);
        }
    }

    @EventLink(value = EventPriority.LOW)
    public void onLook(OnLookEvent event) {
        if (isOverriding()) {
            event.setRotation(rotations);
        }
    }

    @EventLink(value = EventPriority.LOW)
    public void onStrafe(StrafeEvent event) {
        if (isOverriding() && fixesMovement()) {
            event.setYaw(rotations[0]);
        }
    }

    @EventLink(value = EventPriority.LOW)
    public void onJump(JumpEvent event) {
        if (isOverriding() && fixesMovement()) {
            event.setYaw(rotations[0]);
        }
    }

    @EventLink(value = EventPriority.LOW)
    public void onPreMotion(PreMotionEvent event) {
        if (isOverriding()) {
            final float yaw = rotations[0];
            final float pitch = rotations[1];

            event.setYaw(yaw);
            event.setPitch(pitch);

            syncVisualRotations(yaw, pitch);

            mc.thePlayer.rotationYawHead = visualRotations[0];
            mc.thePlayer.renderPitchHead = visualRotations[1];

            serverRotations = new float[]{yaw, pitch};
            lastServerRotations = serverRotations;

            if (hasReachedPlayerRotations()) {
                active = false;
                releaseVisualRotations();
                correctDisabledRotations();
            }

            lastRotations = rotations;
        } else {
            releaseVisualRotations();
            lastRotations = currentPlayerRotations();
        }

        playerRotations = currentPlayerRotations();
        targetRotations = playerRotations.clone();
        smoothed = false;
    }

    private void correctDisabledRotations() {
        final float[] current = currentPlayerRotations();
        final float[] fixedRotations = RotationUtils.resetRotation(RotationUtils.applySensitivityPatch(current, lastRotations));

        final float yawDelta = MathHelper.wrapAngleTo180_float(fixedRotations[0] - mc.thePlayer.rotationYaw);
        final float oldYaw = mc.thePlayer.rotationYaw;
        final float newYaw = fixYaw(oldYaw + yawDelta);
        final float pitchDelta = fixedRotations[1] - mc.thePlayer.rotationPitch;

        mc.thePlayer.prevRotationYaw += newYaw - oldYaw;
        mc.thePlayer.prevRenderArmYaw += newYaw - oldYaw;
        mc.thePlayer.renderArmYaw += newYaw - oldYaw;
        mc.thePlayer.prevRenderArmPitch += pitchDelta;
        mc.thePlayer.renderArmPitch += pitchDelta;
        mc.thePlayer.rotationYaw = newYaw;
        mc.thePlayer.rotationPitch = fixedRotations[1];
    }

    public static void smooth() {
        if (!smoothed) {
            final float targetPitch = targetRotations[1];
            final float targetYaw = lastRotations[0] + MathHelper.wrapAngleTo180_float(targetRotations[0] - lastRotations[0]);

            rotations = RotationUtils.smooth(new float[]{targetYaw, targetPitch}, rotationSpeed + Math.random());

            if (fixesMovement()) {
                mc.thePlayer.movementYaw = rotations[0];
            }

            mc.thePlayer.velocityYaw = rotations[0];
        }
        smoothed = true;
        mc.entityRenderer.getMouseOver(1);
    }

    @AllArgsConstructor
    public enum MoveFix {
        OFF("Off"),
        SILENT("Silent"),
        STRICT("Strict");

        final String name;

        @Override
        public String toString() {
            return name;
        }
    }
}
