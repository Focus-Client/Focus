package unlegit.focus.utilities.impl.client;

import net.minecraft.network.Packet;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.misc.PacketList;

import java.util.Arrays;

public class PacketUtils extends Utility {
    public static void sendPacket(Packet<?> p) {
        mc.getNetHandler().getNetworkManager().sendPacket(p);
    }

    public static void sendSilentPacket(final Packet<?> p) {
        mc.getNetHandler().getNetworkManager().sendSilentPacket(p);
    }

    public static void receivePacket(final Packet p) {
        mc.getNetHandler().getNetworkManager().receivePacket(p);
    }

    public static void receiveSilentPacket(final Packet p) {
        mc.getNetHandler().getNetworkManager().receiveSilentPacket(p);
    }

    public static boolean isClientPacket(final Packet<?> packet) {
        return Arrays.stream(PacketList.serverbound).anyMatch(clazz -> clazz == packet.getClass());
    }

    public static void queue(final Packet<?> packet) {
        if (packet == null) {
            System.out.println("Packet is null");
            return;
        }

        if (isClientPacket(packet)) {
            mc.getNetHandler().addToSendQueue(packet);
        } else {
            mc.getNetHandler().addToReceiveQueue(packet);
        }
    }
    public static class TimedPacket {
        private final Packet<?> packet;
        private final long time;

        public TimedPacket(final Packet<?> packet, final long time) {
            this.packet = packet;
            this.time = time;
        }

        public TimedPacket(final Packet<?> packet) {
            this.packet = packet;
            this.time = System.currentTimeMillis();
        }

        public Packet<?> getPacket() {
            return packet;
        }

        public long getTime() {
            return time;
        }
    }
}
