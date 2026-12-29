package unlegit.focus.modules.impl.movement.speed.impl;

import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.utilities.impl.player.MoveUtils;

public final class PolarFrictionSpeedMode extends SpeedMode {

    private float friction = 1.0F;

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (!MoveUtils.isMoving()) return;

        this.friction = mc.gameSettings.keyBindLeft.isKeyDown() || mc.gameSettings.keyBindRight.isKeyDown() ? 1.017F : 1.033F;

        event.setFriction(event.getFriction() * this.friction);

        if (canAutoJump()) mc.thePlayer.jump();
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null) return;

        if (event.getPacket() instanceof S08PacketPlayerPosLook && mc.thePlayer.onGround) {
            this.friction = 1.0F;
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.friction = 1.0F;
    }
}
