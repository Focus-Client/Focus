package unlegit.focus.modules.impl.combat.velocity.impl;

import net.minecraft.network.play.server.S12PacketEntityVelocity;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.modules.impl.combat.VelocityModule;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;

public class MotionVelocityMode extends VelocityMode {

    @EventLink
    public void onPacket(ServerPacketEvent event) {
        if (mc.thePlayer.isBurning() && VelocityModule.instance().ignoreOnFire.getValue()) {
            return;
        }

        if (event.getPacket() instanceof S12PacketEntityVelocity) {
            S12PacketEntityVelocity p = (S12PacketEntityVelocity) event.getPacket();
            if (p.getEntityID() == mc.thePlayer.getEntityId()) {
                int x = p.getMotionX();
                int y = p.getMotionY();
                int z = p.getMotionZ();
                p.setMotion((int) (x * VelocityModule.instance().xModify.getValue()), (int) (y * VelocityModule.instance().yModify.getValue()), (int) (z * VelocityModule.instance().zModify.getValue()));
            }
        }
    }
}
