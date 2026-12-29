package unlegit.focus.modules.impl.player.nofall.impl;

import net.minecraft.network.play.client.C03PacketPlayer;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;
import unlegit.focus.utilities.impl.client.PacketUtils;

public class PacketNoFallMode extends NoFallMode {
    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (flightActive()) {
            return;
        }

        if (mc.realFallDistance > 3) {
            PacketUtils.sendPacket(new C03PacketPlayer(true));

            if (NoFallMode.instance().vulcanAndVerus.getValue()) {
                PacketUtils.sendPacket(new C03PacketPlayer(true));
            }

            mc.realFallDistance = 0;
        }
    }
}
