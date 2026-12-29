package unlegit.focus.modules.impl.combat.velocity.impl;

import net.minecraft.network.play.server.S12PacketEntityVelocity;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.modules.impl.combat.VelocityModule;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;

public class CancelVelocityMode extends VelocityMode {

    @EventLink
    public void onPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        
        if (mc.thePlayer.isBurning() && VelocityModule.instance().ignoreOnFire.getValue()) {
            return;
        }

        if (event.getPacket() instanceof S12PacketEntityVelocity) {
            S12PacketEntityVelocity p = (S12PacketEntityVelocity) event.getPacket();
            if (p.getEntityID() == mc.thePlayer.getEntityId()) {
                event.setCancelled(true);
            }
        }
    }
}
