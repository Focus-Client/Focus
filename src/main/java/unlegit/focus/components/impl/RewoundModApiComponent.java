package unlegit.focus.components.impl;

import cc.rewound.modapi.RewoundModAPI;
import cc.rewound.modapi.RewoundModAPIImplementation;
import cc.rewound.modapi.packet.RewoundPacket;
import cc.rewound.modapi.packet.impl.clientbound.ClientboundHelloPacket;
import cc.rewound.modapi.packet.impl.clientbound.event.ClientboundPitEventsPacket;
import cc.rewound.modapi.serializer.PacketSerializer;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import net.minecraft.network.play.server.S40PacketDisconnect;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.utilities.Utility;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class RewoundModApiComponent extends Utility implements RewoundModAPIImplementation {

    public static final RewoundModApiComponent INSTANCE = new RewoundModApiComponent();

    private static final String CHANNEL_PREFIX = "rewound:";

    private volatile RewoundPitEvent currentPitEvent;
    private volatile List<RewoundPitEvent> upcomingPitEvents = List.of();
    private volatile boolean onRewound;

    private boolean initialized;
    private boolean handlersRegistered;

    private RewoundModApiComponent() {
    }

    public void init() {
        if (initialized) {
            return;
        }

        try {
            RewoundModAPI.getInstance().setModImplementation(this);
            initialized = true;
        } catch (RuntimeException exception) {
            Focus.Logger.systemLog("Failed to initialize the Rewound Mod API: " + exception.getMessage());
        }
    }

    @Override
    public void onInit() {
        if (handlersRegistered) {
            return;
        }

        handlersRegistered = true;

        RewoundModAPI api = RewoundModAPI.getInstance();
        api.createHandler(ClientboundHelloPacket.class, packet -> onRewound = true);
        api.createHandler(ClientboundPitEventsPacket.class, this::handlePitEvents);
        api.subscribeToEventPacket(ClientboundPitEventsPacket.class);
    }

    @Override
    public boolean sendPacket(RewoundPacket packet) {
        if (!isConnectedToRewound()) {
            return false;
        }

        String channel = RewoundModAPI.getInstance().getRegistry().getIdentifier(packet.getClass());
        if (channel == null) {
            return false;
        }

        if (!mc.isCallingFromMinecraftThread()) {
            mc.addScheduledTask(() -> sendPacket(packet));
            return true;
        }

        if (mc.getNetHandler() == null) {
            return false;
        }

        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        packet.write(new PacketSerializer(buffer));
        mc.getNetHandler().addToSendQueue(new C17PacketCustomPayload(channel, buffer));
        return true;
    }

    @Override
    public boolean isConnectedToRewound() {
        return onRewound;
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (event.getPacket() instanceof S40PacketDisconnect) {
            reset();
            return;
        }

        if (!(event.getPacket() instanceof S3FPacketCustomPayload payload)) {
            return;
        }

        String channel = payload.getChannelName();
        if (channel == null || !channel.startsWith(CHANNEL_PREFIX)
                || !RewoundModAPI.getInstance().getRegistry().getClientboundIdentifiers().contains(channel)) {
            return;
        }

        PacketBuffer buffer = payload.getBufferData();
        byte[] data = new byte[buffer.readableBytes()];
        buffer.getBytes(buffer.readerIndex(), data);

        if (mc.isCallingFromMinecraftThread()) {
            dispatch(channel, data);
        } else {
            mc.addScheduledTask(() -> dispatch(channel, data));
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    private void reset() {
        onRewound = false;
        currentPitEvent = null;
        upcomingPitEvents = List.of();
    }

    private static void dispatch(String channel, byte[] data) {
        try {
            RewoundModAPI.getInstance().handle(channel, new PacketSerializer(Unpooled.wrappedBuffer(data)));
        } catch (RuntimeException ignored) {
        }
    }

    private void handlePitEvents(ClientboundPitEventsPacket packet) {
        List<RewoundPitEvent> upcoming = new ArrayList<>(packet.getUpcoming().size());

        for (ClientboundPitEventsPacket.PitEvent event : packet.getUpcoming()) {
            upcoming.add(toView(event));
        }

        upcoming.sort(Comparator.comparingLong(RewoundPitEvent::startTime));
        upcomingPitEvents = List.copyOf(upcoming);
        currentPitEvent = packet.getCurrent().map(RewoundModApiComponent::toView).orElse(null);
    }

    private static RewoundPitEvent toView(ClientboundPitEventsPacket.PitEvent event) {
        return new RewoundPitEvent(event.getId(), event.getName(), event.isMajor(),
                event.getStartTime(), event.getEndTime());
    }

    public RewoundPitEvent getCurrentPitEvent() {
        return currentPitEvent;
    }

    public List<RewoundPitEvent> getUpcomingPitEvents() {
        return upcomingPitEvents;
    }

    public record RewoundPitEvent(String id, String name, boolean major, long startTime, long endTime) {
    }
}
