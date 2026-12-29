package unlegit.focus.components.impl;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.utilities.impl.player.HealthTrackerUtils;

public final class HealthTrackerComponent {

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        HealthTrackerUtils.onClientPacket(event.getPacket());
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        HealthTrackerUtils.onServerPacket(event.getPacket());
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        HealthTrackerUtils.tick();
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        HealthTrackerUtils.clear();
    }

    @EventLink
    public void onGameStop(GameStopEvent event) {
        HealthTrackerUtils.clear();
    }
}
