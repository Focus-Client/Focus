package unlegit.focus.modules.impl.combat.velocity.impl;

import net.minecraft.network.play.server.S12PacketEntityVelocity;
import unlegit.focus.components.ComponentHandler;
import unlegit.focus.components.impl.StasisComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.modules.impl.combat.VelocityModule;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;

public class StasisVelocityMode extends VelocityMode {
    private boolean active;
    private int ticks;

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (mc.thePlayer.isBurning() && VelocityModule.instance().ignoreOnFire.getValue()) {
            return;
        }
        if (!(event.getPacket() instanceof S12PacketEntityVelocity packet)) {
            return;
        }
        if (packet.getEntityID() != mc.thePlayer.getEntityId()) {
            return;
        }
        StasisComponent stasis = ComponentHandler.getStasisComponent();
        if (stasis == null) {
            return;
        }
        stasis.setHypixelMode(true);
        stasis.setShiftPlaceThroughWalls(false);
        stasis.enable();
        this.active = true;
        this.ticks = 0;
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        if (!this.active) {
            return;
        }
        this.ticks++;
        if (this.ticks > VelocityModule.stasisTicks.getValue().intValue()) {
            this.release();
        }
    }

    @Override
    public void onDisable() {
        this.release();
    }

    private void release() {
        this.active = false;
        this.ticks = 0;
        StasisComponent stasis = ComponentHandler.getStasisComponent();
        if (stasis != null) {
            stasis.disable();
        }
    }
}
