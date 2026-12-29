package unlegit.focus.components.impl;

import net.minecraft.network.Packet;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.utilities.impl.client.PacketUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

// pasted from Yuri, but I made this from scratch anyway so it doesn't matter

public final class BlinkComponent {
    private static final int MAX_BUFFERED_PACKETS = 8192;
    private static final int FLUSH_BATCH = 32;
    private static final int DRAIN_BATCH = 8;

    private static final Object LOCK = new Object();
    private static final Deque<Packet<?>> SEND_PACKETS = new ArrayDeque<>();
    private static final Deque<Packet<?>> RECEIVE_PACKETS = new ArrayDeque<>();

    private static boolean enabled;
    private static boolean cancelReceived;

    public static void enable(boolean clientPacketsOnly) {
        synchronized (LOCK) {
            cancelReceived = !clientPacketsOnly;
            enabled = true;
        }
    }

    public static void disable() {
        synchronized (LOCK) {
            enabled = false;
        }
    }

    public static boolean isEnabled() {
        synchronized (LOCK) {
            return enabled;
        }
    }

    public static void flush() {
        List<Packet<?>> sends = new ArrayList<>();
        List<Packet<?>> receives = new ArrayList<>();

        synchronized (LOCK) {
            for (int i = 0; i < FLUSH_BATCH && !SEND_PACKETS.isEmpty(); i++) {
                sends.add(SEND_PACKETS.pollFirst());
            }

            receives.addAll(RECEIVE_PACKETS);
            RECEIVE_PACKETS.clear();
        }

        deliver(sends, receives);
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        Packet<?> packet = event.getPacket();
        if (packet == null) {
            return;
        }

        synchronized (LOCK) {
            if (!enabled && SEND_PACKETS.isEmpty()) {
                return;
            }

            buffer(SEND_PACKETS, packet);
        }

        event.setCancelled(true);
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        Packet<?> packet = event.getPacket();
        if (packet == null) {
            return;
        }

        synchronized (LOCK) {
            if (!(enabled && cancelReceived) && RECEIVE_PACKETS.isEmpty()) {
                return;
            }

            buffer(RECEIVE_PACKETS, packet);
        }

        event.setCancelled(true);
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        List<Packet<?>> sends = null;
        List<Packet<?>> receives = null;

        synchronized (LOCK) {
            if (!(enabled && cancelReceived) && !RECEIVE_PACKETS.isEmpty()) {
                receives = new ArrayList<>(RECEIVE_PACKETS);
                RECEIVE_PACKETS.clear();
            }

            if (!enabled && !SEND_PACKETS.isEmpty()) {
                sends = new ArrayList<>(Math.min(DRAIN_BATCH, SEND_PACKETS.size()));
                for (int i = 0; i < DRAIN_BATCH && !SEND_PACKETS.isEmpty(); i++) {
                    sends.add(SEND_PACKETS.pollFirst());
                }
            }
        }

        deliver(sends, receives);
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
            enabled = false;
            cancelReceived = false;
            SEND_PACKETS.clear();
            RECEIVE_PACKETS.clear();
        }
    }

    private static void buffer(Deque<Packet<?>> queue, Packet<?> packet) {
        if (queue.size() >= MAX_BUFFERED_PACKETS) {
            queue.pollFirst();
        }

        queue.addLast(packet);
    }

    private static void deliver(List<Packet<?>> sends, List<Packet<?>> receives) {
        boolean hasSends = sends != null && !sends.isEmpty();
        boolean hasReceives = receives != null && !receives.isEmpty();

        if (!hasSends && !hasReceives) {
            return;
        }

        if (mc.getNetHandler() == null || mc.getNetHandler().getNetworkManager() == null) {
            return;
        }

        if (hasSends) {
            for (Packet<?> packet : sends) {
                PacketUtils.sendSilentPacket(packet);
            }
        }

        if (hasReceives) {
            for (Packet<?> packet : receives) {
                PacketUtils.receiveSilentPacket(packet);
            }
        }
    }
}
