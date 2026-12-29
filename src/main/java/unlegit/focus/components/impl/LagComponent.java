package unlegit.focus.components.impl;

import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;

import java.util.ArrayDeque;
import java.util.Deque;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

// a proper lag manager that actually works and doesn't just drop packets like a retard
// can't skid any other client's because they're all garbage
public final class LagComponent {

    private static final int MAX_LAGGED_PACKETS = 16384;
    private static final Object LOCK = new Object();
    private static final Deque<TimedPacket> CLIENT_PACKETS = new ArrayDeque<>();
    private static final Deque<TimedPacket> SERVER_PACKETS = new ArrayDeque<>();

    private static boolean active;
    private static boolean lagClientPackets;
    private static boolean lagServerPackets;
    private static boolean flushing;
    private static int ping;

    private static boolean hasServerPosition;
    private static double serverX;
    private static double serverY;
    private static double serverZ;

    public static void enable(int ping) {
        enable(ping, true, true);
    }

    public static void enable(int ping, boolean clientPacketsOnly) {
        enable(ping, true, !clientPacketsOnly);
    }

    // made for Backtrack but can be used else where
    public static void enable(int ping, boolean lagClient, boolean lagServer) {
        synchronized (LOCK) {
            boolean wasActive = active;

            LagComponent.ping = Math.max(0, ping);
            lagClientPackets = lagClient;
            lagServerPackets = lagServer;
            active = true;

            if (lagClient && !wasActive && CLIENT_PACKETS.isEmpty() && mc.thePlayer != null) {
                serverX = mc.thePlayer.posX;
                serverY = mc.thePlayer.posY;
                serverZ = mc.thePlayer.posZ;
                hasServerPosition = true;
            }
        }
    }

    public static void disable() {
        synchronized (LOCK) {
            active = false;
        }
    }

    public static void flush() {
        synchronized (LOCK) {
            flushing = true;
        }
    }

    public static boolean isEnabled() {
        synchronized (LOCK) {
            return active;
        }
    }

    public static void renderLaggedPosition() {
        double x;
        double y;
        double z;

        synchronized (LOCK) {
            if (!hasServerPosition || CLIENT_PACKETS.isEmpty() || mc.getRenderManager() == null) {
                return;
            }

            x = serverX;
            y = serverY;
            z = serverZ;
        }

        Render3DUtils.renderPlayerPosition(
                x - mc.getRenderManager().viewerPosX,
                y - mc.getRenderManager().viewerPosY,
                z - mc.getRenderManager().viewerPosZ
        );
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onClientPacket(ClientPacketEvent event) {
        Packet<?> packet = event.getPacket();

        if (enqueue(CLIENT_PACKETS, packet, false)) {
            event.setCancelled(true);
        } else {
            track(packet);
        }
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onServerPacket(ServerPacketEvent event) {
        if (enqueue(SERVER_PACKETS, event.getPacket(), true)) {
            event.setCancelled(true);
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        releaseDue(CLIENT_PACKETS, true);
        releaseDue(SERVER_PACKETS, false);

        synchronized (LOCK) {
            flushing = false;
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    @EventLink
    public void onGameStop(GameStopEvent event) {
        reset();
    }

    private static void reset() {
        synchronized (LOCK) {
            active = false;
            lagClientPackets = false;
            lagServerPackets = false;
            flushing = false;
            ping = 0;
            hasServerPosition = false;
            serverX = 0.0D;
            serverY = 0.0D;
            serverZ = 0.0D;
            CLIENT_PACKETS.clear();
            SERVER_PACKETS.clear();
        }
    }

    private static void track(Packet<?> packet) {
        if (!(packet instanceof C03PacketPlayer player) || !player.isMoving()) {
            return;
        }

        synchronized (LOCK) {
            serverX = player.getPositionX();
            serverY = player.getPositionY();
            serverZ = player.getPositionZ();
            hasServerPosition = true;
        }
    }

    private static boolean enqueue(Deque<TimedPacket> queue, Packet<?> packet, boolean server) {
        if (packet == null) {
            return false;
        }

        synchronized (LOCK) {
            boolean draining = !queue.isEmpty();
            boolean lagged = server ? lagServerPackets : lagClientPackets;

            if (!draining && (!active || ping <= 0 || !lagged)) {
                return false;
            }

            if (queue.size() >= MAX_LAGGED_PACKETS) {
                return false;
            }

            long releaseAt = System.currentTimeMillis() + (active ? ping : 0);
            TimedPacket last = queue.peekLast();

            if (last != null && last.releaseAt > releaseAt) {
                releaseAt = last.releaseAt;
            }

            queue.addLast(new TimedPacket(packet, releaseAt));
            return true;
        }
    }

    private static void releaseDue(Deque<TimedPacket> queue, boolean client) {
        while (true) {
            TimedPacket timed;

            synchronized (LOCK) {
                timed = queue.peekFirst();

                if (timed == null || (!flushing && timed.releaseAt > System.currentTimeMillis())) {
                    return;
                }

                queue.pollFirst();
            }

            deliver(timed.packet, client);
        }
    }

    private static void deliver(Packet<?> packet, boolean client) {
        if (mc.getNetHandler() == null || mc.getNetHandler().getNetworkManager() == null) {
            return;
        }

        if (client) {
            track(packet);
            PacketUtils.sendSilentPacket(packet);
        } else {
            PacketUtils.receiveSilentPacket(packet);
        }
    }

    private static final class TimedPacket {
        private final Packet<?> packet;
        private final long releaseAt;

        private TimedPacket(Packet<?> packet, long releaseAt) {
            this.packet = packet;
            this.releaseAt = releaseAt;
        }
    }
}
