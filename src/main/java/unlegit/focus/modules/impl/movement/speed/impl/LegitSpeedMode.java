package unlegit.focus.modules.impl.movement.speed.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

public final class LegitSpeedMode extends SpeedMode {

    // I have to make this low so that it can't override other rotations
    @EventLink(value = EventPriority.LOW)
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null) return;

        if (!Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled() && KillAuraModule.target == null && MoveUtils.isMoving() && mc.thePlayer.onGround && !mc.gameSettings.keyBindJump.isKeyDown() && !(mc.thePlayer.isInLava() || mc.thePlayer.isInWater() || mc.thePlayer.isInWeb)) {
            RotationComponent.setRotations(new float[]{RotationUtils.getMovementYaw(), mc.thePlayer.rotationPitch}, 10, RotationComponent.MoveFix.SILENT);
        }
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (canAutoJump()) mc.thePlayer.jump();
    }
}
