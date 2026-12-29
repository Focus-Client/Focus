package unlegit.focus.modules.impl.combat;

import io.netty.buffer.Unpooled;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.*;
import net.minecraft.network.play.server.S14PacketEntity.S15PacketEntityRelMove;
import net.minecraft.network.play.server.S14PacketEntity.S17PacketEntityLookMove;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.components.impl.LagComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import unlegit.focus.utilities.impl.render.Render3DUtils;

public class BacktrackModule extends Module {

    public BacktrackModule() {
        super("Backtrack", "Allows you to backtrack players' positions", ModuleCategory.COMBAT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.LAG);
    public static final NumberSetting minRange = number("Min Range", 3.0, 1.0, 6.0, 0.1);
    public static final NumberSetting maxRange = number("Max Range", 6.0, 1.0, 6.0, 0.1);
    public static final NumberSetting delay = number("Delay", 200.0, 0.0, 1000.0, 10.0);
    public static final NumberSetting chance = number("Chance", 100.0, 5.0, 100.0, 1.0);
    public static final BoolSetting resetOnVelocity = bool("Reset On Velocity", true);
    public static final BoolSetting render = bool("Render", true);
    public static final BoolSetting onlyKillAura = bool("Only Kill Aura", true);
    public static final BoolSetting teammates = bool("Teammates", false);

    public enum Mode {
        LAG("Lag"),
        POSITION_SPOOF("Position Spoof");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static final double VISIBLE_REACH = 3.0;

    private final ArrayDeque<Held> held = new ArrayDeque<>();
    private volatile boolean holding;
    private volatile boolean flush;
    private volatile boolean lagging;
    private volatile int targetId = -1;
    private volatile EntityLivingBase trackedEntity;
    private volatile Vec3 realPosition;
    private int realX;
    private int realY;
    private int realZ;
    private long retryAt;
    private NetHandlerPlayClient connection;

    @EventLink
    public void onTick(TickEvent event) {;
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        NetHandlerPlayClient current = mc.getNetHandler();

        if (mc.thePlayer == null || mc.theWorld == null || current == null || current != connection) {
            clear();
            connection = current;
            return;
        }

        if (flush) {
            stop();
        }

        EntityLivingBase target = resolveTarget();

        if (target == null || !target.isEntityAlive() || !mc.thePlayer.isEntityAlive() || velocityActive()) {
            stop();
            return;
        }

        if (target.getEntityId() != targetId) {
            stop();

            long now = System.currentTimeMillis();

            if (now < retryAt) {
                return;
            }

            if (Math.random() * 100.0 > chance.getValue()) {
                retryAt = now + (long) delay.getValue().doubleValue();
                return;
            }

            begin(target);
        }

        if (mode.getValue() == Mode.LAG) {
            updateLag(target);
            return;
        }

        release();

        Vec3 position = realPosition;

        if (holding && position != null && !inRange(target, position)) {
            stop();
        }
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onServerPacket(ServerPacketEvent event) {
        Packet<?> packet = event.getPacket();

        if (packet == null) {
            return;
        }

        if (mode.getValue() == Mode.LAG) {
            trackLag(packet);
            return;
        }

        if (event.isCancelled()) {
            return;
        }

        synchronized (held) {
            EntityLivingBase target = trackedEntity;

            if (target == null || targetId == -1) {
                return;
            }

            if (isFlushPacket(packet)) {
                if (!holding) {
                    return;
                }

                held.addLast(new Held(packet, 0L));
                flush = true;
                event.setCancelled(true);
                return;
            }

            boolean moved = follow(packet);
            Vec3 position = realPosition;

            if (moved && position != null) {
                boolean valid = inRange(target, position);

                if (!holding) {
                    if (!valid) {
                        return;
                    }

                    holding = true;
                } else if (!valid) {
                    held.addLast(new Held(packet, 0L));
                    flush = true;
                    event.setCancelled(true);
                    return;
                }
            }

            if (!holding) {
                return;
            }

            held.addLast(new Held(packet, System.currentTimeMillis() + (long) delay.getValue().doubleValue()));
        }

        event.setCancelled(true);
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (flush) {
            stop();
        } else if (mode.getValue() == Mode.POSITION_SPOOF) {
            release();
        }

        Vec3 position = realPosition;

        if (!render.getValue() || mc.thePlayer == null || mc.theWorld == null || !holding || position == null) {
            return;
        }

        Render3DUtils.renderPlayerPosition(position.xCoord - mc.getRenderManager().viewerPosX, position.yCoord - mc.getRenderManager().viewerPosY, position.zCoord - mc.getRenderManager().viewerPosZ);
    }

    public boolean isLagging() {
        return lagging;
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        clear();
    }

    @Override
    public void onEnable() {
        super.onEnable();
        clear();
        retryAt = 0L;
        connection = mc.getNetHandler();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        stop();
    }

    private void updateLag(EntityLivingBase target) {
        Vec3 position = realPosition;

        if (position != null && inRange(target, position)) {
            lagging = true;
            holding = true;
            LagComponent.enable((int) delay.getValue().doubleValue(), false, true);
        } else {
            holding = false;
            releaseLag();
        }
    }

    private void trackLag(Packet<?> packet) {
        synchronized (held) {
            if (trackedEntity == null || targetId == -1) {
                return;
            }

            if (isFlushPacket(packet)) {
                flush = true;
                return;
            }

            follow(packet);
        }
    }

    private void releaseLag() {
        if (!lagging) {
            return;
        }

        lagging = false;
        LagComponent.disable();
        LagComponent.flush();
    }

    private boolean velocityActive() {
        return resetOnVelocity.getValue() && mc.thePlayer != null && mc.thePlayer.hurtTime > 0;
    }

    private boolean isFlushPacket(Packet<?> packet) {
        if (packet instanceof S08PacketPlayerPosLook) {
            return true;
        }

        if (packet instanceof S13PacketDestroyEntities) {
            for (int id : ((S13PacketDestroyEntities) packet).getEntityIDs()) {
                if (id == targetId) {
                    return true;
                }
            }

            return false;
        }

        return resetOnVelocity.getValue()
                && packet instanceof S12PacketEntityVelocity
                && mc.thePlayer != null
                && ((S12PacketEntityVelocity) packet).getEntityID() == mc.thePlayer.getEntityId();
    }

    private boolean follow(Packet<?> packet) {
        Move move = parse(packet);

        if (move == null || move.id != targetId) {
            return false;
        }

        if (move.absolute) {
            realX = move.x;
            realY = move.y;
            realZ = move.z;
        } else {
            realX += move.x;
            realY += move.y;
            realZ += move.z;
        }

        realPosition = new Vec3(realX / 32.0, realY / 32.0, realZ / 32.0);
        return true;
    }

    private void begin(EntityLivingBase target) {
        synchronized (held) {
            held.clear();
            trackedEntity = target;
            targetId = target.getEntityId();
            realX = target.serverPosX;
            realY = target.serverPosY;
            realZ = target.serverPosZ;
            realPosition = new Vec3(realX / 32.0, realY / 32.0, realZ / 32.0);
            holding = false;
            flush = false;
        }
    }

    private void stop() {
        List<Packet<?>> packets;

        synchronized (held) {
            holding = false;
            flush = false;
            packets = drain(true);
            targetId = -1;
            trackedEntity = null;
            realPosition = null;
        }

        releaseLag();
        deliver(packets);
    }

    private void release() {
        List<Packet<?>> packets;

        synchronized (held) {
            packets = drain(false);

            if (holding && held.isEmpty()) {
                holding = false;
                flush = false;

                EntityLivingBase target = trackedEntity;

                if (target != null) {
                    realX = target.serverPosX;
                    realY = target.serverPosY;
                    realZ = target.serverPosZ;
                    realPosition = new Vec3(realX / 32.0, realY / 32.0, realZ / 32.0);
                }
            }
        }

        deliver(packets);
    }

    private void clear() {
        synchronized (held) {
            holding = false;
            flush = false;
            held.clear();
            targetId = -1;
            trackedEntity = null;
            realPosition = null;
        }

        releaseLag();
    }

    private List<Packet<?>> drain(boolean all) {
        List<Packet<?>> packets = new ArrayList<>();
        long now = System.currentTimeMillis();

        while (!held.isEmpty() && (all || held.peekFirst().releaseAt <= now)) {
            packets.add(held.pollFirst().packet);
        }

        return packets;
    }

    private void deliver(List<Packet<?>> packets) {
        NetHandlerPlayClient handler = mc.getNetHandler();

        if (packets.isEmpty() || handler == null || handler != connection || handler.getNetworkManager() == null) {
            return;
        }

        for (Packet<?> packet : packets) {
            PacketUtils.receiveSilentPacket(packet);
        }
    }

    private EntityLivingBase resolveTarget() {
        Entity entity;

        if (onlyKillAura.getValue()) {
            KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
            entity = aura != null && aura.isEnabled() ? KillAuraModule.target : null;
        } else {
            entity = PlayerUtils.getNearestTarget(maxRange.getValue().floatValue(), teammates.getValue());
        }

        return entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null;
    }

    private boolean inRange(EntityLivingBase target, Vec3 position) {
        if (mc.thePlayer == null) {
            return false;
        }

        Vec3 eye = mc.thePlayer.getPositionEyes(1.0F);
        double half = target.width / 2.0;
        AxisAlignedBB trackedBox = new AxisAlignedBB(
                position.xCoord - half,
                position.yCoord,
                position.zCoord - half,
                position.xCoord + half,
                position.yCoord + target.height,
                position.zCoord + half
        );

        double trackedDistance = eye.distanceTo(closestPoint(eye, trackedBox));
        double visibleDistance = eye.distanceTo(closestPoint(eye, target.getEntityBoundingBox()));

        return visibleDistance <= VISIBLE_REACH
                && trackedDistance >= minRange.getValue()
                && trackedDistance < maxRange.getValue();
    }

    private static Vec3 closestPoint(Vec3 point, AxisAlignedBB box) {
        return new Vec3(
                Math.max(box.minX, Math.min(box.maxX, point.xCoord)),
                Math.max(box.minY, Math.min(box.maxY, point.yCoord)),
                Math.max(box.minZ, Math.min(box.maxZ, point.zCoord))
        );
    }

    private static Move parse(Packet<?> packet) {
        if (packet instanceof S18PacketEntityTeleport) {
            S18PacketEntityTeleport teleport = (S18PacketEntityTeleport) packet;
            return new Move(teleport.getEntityId(), true, teleport.getX(), teleport.getY(), teleport.getZ());
        }

        if (!(packet instanceof S14PacketEntity)) {
            return null;
        }

        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());

        try {
            packet.writePacketData(buffer);

            int id = buffer.readVarIntFromBuffer();

            if (packet instanceof S15PacketEntityRelMove || packet instanceof S17PacketEntityLookMove) {
                return new Move(id, false, buffer.readByte(), buffer.readByte(), buffer.readByte());
            }

            return new Move(id, false, 0, 0, 0);
        } catch (IOException e) {
            return null;
        } finally {
            buffer.release();
        }
    }

    private static final class Held {
        private final Packet<?> packet;
        private final long releaseAt;

        private Held(Packet<?> packet, long releaseAt) {
            this.packet = packet;
            this.releaseAt = releaseAt;
        }
    }

    private static final class Move {
        private final int id;
        private final boolean absolute;
        private final int x;
        private final int y;
        private final int z;

        private Move(int id, boolean absolute, int x, int y, int z) {
            this.id = id;
            this.absolute = absolute;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}