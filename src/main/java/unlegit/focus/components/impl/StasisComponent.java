package unlegit.focus.components.impl;

import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S04PacketEntityEquipment;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S0APacketUseBed;
import net.minecraft.network.play.server.S0BPacketAnimation;
import net.minecraft.network.play.server.S0CPacketSpawnPlayer;
import net.minecraft.network.play.server.S0DPacketCollectItem;
import net.minecraft.network.play.server.S0EPacketSpawnObject;
import net.minecraft.network.play.server.S0FPacketSpawnMob;
import net.minecraft.network.play.server.S00PacketKeepAlive;
import net.minecraft.network.play.server.S10PacketSpawnPainting;
import net.minecraft.network.play.server.S11PacketSpawnExperienceOrb;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S13PacketDestroyEntities;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.network.play.server.S19PacketEntityHeadLook;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S1BPacketEntityAttach;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;
import net.minecraft.network.play.server.S1DPacketEntityEffect;
import net.minecraft.network.play.server.S1EPacketRemoveEntityEffect;
import net.minecraft.network.play.server.S20PacketEntityProperties;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S24PacketBlockAction;
import net.minecraft.network.play.server.S25PacketBlockBreakAnim;
import net.minecraft.network.play.server.S26PacketMapChunkBulk;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S28PacketEffect;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S2CPacketSpawnGlobalEntity;
import net.minecraft.network.play.server.S33PacketUpdateSign;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.network.play.server.S38PacketPlayerListItem;
import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3DPacketDisplayScoreboard;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.network.play.server.S40PacketDisconnect;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.network.play.server.S47PacketPlayerListHeaderFooter;
import net.minecraft.network.play.server.S48PacketResourcePackSend;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.BlockUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class StasisComponent {
    private static final int MAX_HOLD_TICKS = 280;
    private static final long MAX_HOLD_MS = 14000L;
    private static final double EPSILON = 1.0E-6;
    private static final int LOCK_TICKS = 2;

    private final Deque<Packet<?>> heldPackets = new ArrayDeque<>();
    private boolean hypixelMode;
    private boolean shiftPlaceThroughWalls;
    private boolean active;
    private boolean frozenOnGround;
    private boolean resyncPosition;
    private boolean knockbackPending;
    private boolean holdingPackets;
    private boolean packetsWereHeld;
    private boolean releasingPackets;
    private int lockedTicks;
    private int knockbackTicks;
    private int heldTicks;
    private int ticksSincePositionSync;
    private int lastPlaceTick;
    private long holdStartMs;
    private double frozenX;
    private double frozenY;
    private double frozenZ;
    private double savedMotionX;
    private double savedMotionY;
    private double savedMotionZ;
    private float savedFallDistance;
    private boolean motionSaved;

    public void setHypixelMode(boolean hypixelMode) {
        this.hypixelMode = hypixelMode;
    }

    public void setShiftPlaceThroughWalls(boolean shiftPlaceThroughWalls) {
        this.shiftPlaceThroughWalls = shiftPlaceThroughWalls;
    }

    public void enable() {
        enable(this.hypixelMode, this.shiftPlaceThroughWalls);
    }

    public void enable(boolean hypixelMode, boolean shiftPlaceThroughWalls) {
        this.hypixelMode = hypixelMode;
        this.shiftPlaceThroughWalls = shiftPlaceThroughWalls;
        this.lockedTicks = 0;
        if (!isInWorld()) {
            this.active = false;
            return;
        }
        this.saveMotion();
        this.frozenOnGround = mc.thePlayer.onGround;
        this.captureFrozenPosition();
        this.resyncPosition = false;
        this.knockbackPending = false;
        this.holdingPackets = false;
        this.packetsWereHeld = false;
        this.releasingPackets = false;
        this.knockbackTicks = 0;
        this.heldTicks = 0;
        this.ticksSincePositionSync = 0;
        this.lastPlaceTick = -1;
        this.holdStartMs = 0L;
        this.active = true;
    }

    public void disable() {
        boolean lockInputAfter = this.active && isInWorld();
        boolean restoreMotionAfter = isInWorld() && this.motionSaved && !this.packetsWereHeld;
        this.releaseHeldPackets();
        if (restoreMotionAfter) {
            this.restoreMotion();
        }
        this.active = false;
        this.frozenOnGround = false;
        this.resyncPosition = false;
        this.knockbackPending = false;
        this.holdingPackets = false;
        this.packetsWereHeld = false;
        this.releasingPackets = false;
        this.knockbackTicks = 0;
        this.heldTicks = 0;
        this.ticksSincePositionSync = 0;
        this.lastPlaceTick = -1;
        this.holdStartMs = 0L;
        this.motionSaved = false;
        if (lockInputAfter) {
            this.lockedTicks = LOCK_TICKS;
        }
    }

    public boolean isEnabled() {
        return this.active;
    }

    public boolean isHypixelModeActive() {
        return this.active && this.hypixelMode;
    }

    public boolean isHoldingPackets() {
        return this.active && this.hypixelMode && this.holdingPackets;
    }

    public boolean isProgressActive() {
        return this.isHoldingPackets();
    }

    public float getProgressFraction() {
        return Math.max(0.0F, Math.min(1.0F, this.heldTicks / (float) MAX_HOLD_TICKS));
    }

    public String getProgressLabel() {
        return "Stasis";
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        this.discardHeldPackets();
        this.lockedTicks = 0;
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (this.active && isInWorld() && !this.resyncPosition && !this.knockbackPending) {
            this.freezePlayer();
        }
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        if (!this.active || !isInWorld()) {
            return;
        }
        if (this.resyncPosition) {
            this.captureFrozenPosition();
            this.resyncPosition = false;
        } else if (this.knockbackPending) {
            if (++this.knockbackTicks >= 2) {
                this.captureFrozenPosition();
                this.knockbackPending = false;
                this.knockbackTicks = 0;
                this.freezePlayer();
            }
        } else {
            this.freezePlayer();
        }
    }

    @EventLink
    public void onMove(MoveEvent event) {
        if (this.lockedTicks > 0) {
            event.setForward(0.0F);
            event.setStrafe(0.0F);
            event.setJump(false);
            event.setSneak(false);
            this.lockedTicks--;
            return;
        }
        if (this.active) {
            event.setForward(0.0F);
            event.setStrafe(0.0F);
            event.setJump(false);
            event.setSneak(this.isShiftPlacing());
        }
    }

    @EventLink
    public void onRightClick(RightClickEvent event) {
        if (!this.isShiftPlacing()) {
            return;
        }
        if (this.lastPlaceTick == mc.thePlayer.ticksExisted) {
            event.setCancelled(true);
        } else if (this.tryPlaceThroughWall()) {
            this.lastPlaceTick = mc.thePlayer.ticksExisted;
            event.setCancelled(true);
        }
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onServerPacket(ServerPacketEvent event) {
        if (!this.active || event.isCancelled()) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (packet == null) {
            return;
        }
        if (this.isWorldChangePacket(packet) || !isInWorld()) {
            this.discardHeldPackets();
            return;
        }
        if (packet instanceof S08PacketPlayerPosLook) {
            if (this.hypixelMode && this.holdingPackets) {
                this.holdPacket(packet);
                event.setCancelled(true);
            } else {
                this.resyncPosition = true;
            }
            return;
        }
        if (!this.hypixelMode) {
            if (this.isSelfKnockback(packet)) {
                this.knockbackPending = true;
                this.knockbackTicks = 0;
            }
            return;
        }
        if (!this.holdingPackets) {
            if (this.isSelfKnockback(packet) || this.isExplosionKnockback(packet)) {
                this.startHolding();
                this.holdPacket(packet);
                event.setCancelled(true);
            }
        } else if (!this.isConnectionPacket(packet)) {
            if (this.isPassthroughPacket(packet)) {
                PacketUtils.receiveSilentPacket(packet);
                event.setCancelled(true);
            } else {
                this.holdPacket(packet);
                event.setCancelled(true);
            }
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        if (!this.active || !this.hypixelMode || !this.holdingPackets) {
            return;
        }
        if (!isInWorld() || mc.thePlayer.isDead) {
            this.discardHeldPackets();
            return;
        }
        if (this.heldPackets.isEmpty()) {
            this.discardHeldPackets();
            return;
        }
        this.heldTicks++;
        if (this.holdExpired()) {
            this.releaseHeldPackets();
        }
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (!this.active || !isInWorld() || this.resyncPosition || this.knockbackPending) {
            return;
        }
        if (!(event.getPacket() instanceof C03PacketPlayer packet)) {
            return;
        }
        if (this.ticksSincePositionSync >= 20) {
            event.setCancelled(true);
            this.sendFrozenPosition(packet);
            this.ticksSincePositionSync = 0;
        } else if (!(packet instanceof C03PacketPlayer.C04PacketPlayerPosition)
                && !(packet instanceof C03PacketPlayer.C06PacketPlayerPosLook)) {
            this.ticksSincePositionSync++;
        } else {
            event.setCancelled(true);
            this.sendStationaryPacket(packet);
            this.ticksSincePositionSync++;
        }
    }

    private static boolean isInWorld() {
        return mc.thePlayer != null && mc.theWorld != null;
    }

    private void freezePlayer() {
        if (!isInWorld()) {
            this.active = false;
            return;
        }
        mc.thePlayer.motionX = 0.0;
        mc.thePlayer.motionY = 0.0;
        mc.thePlayer.motionZ = 0.0;
        mc.thePlayer.fallDistance = 0.0F;
        mc.thePlayer.setPosition(this.frozenX, this.frozenY, this.frozenZ);
        mc.thePlayer.onGround = this.frozenOnGround;
    }

    private void captureFrozenPosition() {
        if (!isInWorld()) {
            this.active = false;
            return;
        }
        this.frozenX = mc.thePlayer.posX;
        this.frozenY = mc.thePlayer.getEntityBoundingBox().minY;
        this.frozenZ = mc.thePlayer.posZ;
        this.frozenOnGround = mc.thePlayer.onGround;
    }

    private void saveMotion() {
        this.savedMotionX = mc.thePlayer.motionX;
        this.savedMotionY = mc.thePlayer.motionY;
        this.savedMotionZ = mc.thePlayer.motionZ;
        this.savedFallDistance = mc.thePlayer.fallDistance;
        this.motionSaved = true;
    }

    private void restoreMotion() {
        mc.thePlayer.motionX = this.savedMotionX;
        mc.thePlayer.motionY = this.savedMotionY;
        mc.thePlayer.motionZ = this.savedMotionZ;
        mc.thePlayer.fallDistance = this.savedFallDistance;
    }

    private void sendFrozenPosition(C03PacketPlayer packet) {
        if (packet.getRotating()) {
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C06PacketPlayerPosLook(
                    this.frozenX, this.frozenY, this.frozenZ, packet.getYaw(), packet.getPitch(), this.frozenOnGround));
        } else {
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C04PacketPlayerPosition(
                    this.frozenX, this.frozenY, this.frozenZ, this.frozenOnGround));
        }
    }

    private void sendStationaryPacket(C03PacketPlayer packet) {
        if (packet.getRotating()) {
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C05PacketPlayerLook(
                    packet.getYaw(), packet.getPitch(), this.frozenOnGround));
        } else {
            PacketUtils.sendSilentPacket(new C03PacketPlayer(this.frozenOnGround));
        }
    }

    private boolean isShiftPlacing() {
        return this.active
                && this.hypixelMode
                && this.shiftPlaceThroughWalls
                && isInWorld()
                && mc.currentScreen == null
                && mc.gameSettings.keyBindSneak.isKeyDown();
    }

    private boolean tryPlaceThroughWall() {
        if (!isInWorld()) {
            return false;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return false;
        }
        double reach = mc.playerController.getBlockReachDistance();
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0F);
        Vec3 look = mc.thePlayer.getLook(1.0F);
        Vec3 rayEnd = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(eyes, rayEnd, false, false, false);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || hit.getBlockPos() == null || hit.hitVec == null) {
            return false;
        }
        BlockPos hitPos = hit.getBlockPos();
        Vec3 hitVec = hit.hitVec;
        double nearest = Double.MAX_VALUE;
        EnumFacing exitFace = null;
        double localX = hitVec.xCoord - hitPos.getX();
        double localY = hitVec.yCoord - hitPos.getY();
        double localZ = hitVec.zCoord - hitPos.getZ();
        if (look.xCoord > EPSILON) {
            double distX = (1.0 - localX) / look.xCoord;
            if (distX > EPSILON && distX < nearest) {
                nearest = distX;
                exitFace = EnumFacing.EAST;
            }
        } else if (look.xCoord < -EPSILON) {
            double distX = (0.0 - localX) / look.xCoord;
            if (distX > EPSILON && distX < nearest) {
                nearest = distX;
                exitFace = EnumFacing.WEST;
            }
        }
        if (look.yCoord > EPSILON) {
            double distY = (1.0 - localY) / look.yCoord;
            if (distY > EPSILON && distY < nearest) {
                nearest = distY;
                exitFace = EnumFacing.UP;
            }
        } else if (look.yCoord < -EPSILON) {
            double distY = (0.0 - localY) / look.yCoord;
            if (distY > EPSILON && distY < nearest) {
                nearest = distY;
                exitFace = EnumFacing.DOWN;
            }
        }
        if (look.zCoord > EPSILON) {
            double distZ = (1.0 - localZ) / look.zCoord;
            if (distZ > EPSILON && distZ < nearest) {
                nearest = distZ;
                exitFace = EnumFacing.SOUTH;
            }
        } else if (look.zCoord < -EPSILON) {
            double distZ = (0.0 - localZ) / look.zCoord;
            if (distZ > EPSILON && distZ < nearest) {
                nearest = distZ;
                exitFace = EnumFacing.NORTH;
            }
        }
        if (exitFace == null) {
            return false;
        }
        Vec3 placeHitVec = hitVec.addVector(look.xCoord * nearest, look.yCoord * nearest, look.zCoord * nearest);
        BlockPos placePos = hitPos.offset(exitFace);
        if (BlockUtils.isReplaceable(hitPos) || !BlockUtils.isReplaceable(placePos)) {
            return false;
        }
        if (!((ItemBlock) held.getItem()).canPlaceBlockOnSide(mc.theWorld, hitPos, exitFace, mc.thePlayer, held)) {
            return false;
        }
        if (mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, held, hitPos, exitFace, placeHitVec)) {
            mc.thePlayer.swingItem();
            return true;
        }
        return false;
    }

    private void holdPacket(Packet<?> packet) {
        synchronized (this.heldPackets) {
            this.heldPackets.addLast(packet);
        }
    }

    private void startHolding() {
        this.holdingPackets = true;
        this.packetsWereHeld = true;
        this.heldTicks = 0;
        this.holdStartMs = System.currentTimeMillis();
    }

    private void releaseHeldPackets() {
        ArrayList<Packet<?>> packets = new ArrayList<>();
        synchronized (this.heldPackets) {
            while (!this.heldPackets.isEmpty()) {
                packets.add(this.heldPackets.removeFirst());
            }
        }
        this.heldTicks = 0;
        this.holdStartMs = 0L;
        this.releasingPackets = true;
        try {
            for (Packet<?> packet : packets) {
                if (this.isSelfKnockback(packet)) {
                    this.knockbackPending = true;
                    this.knockbackTicks = 0;
                }
                PacketUtils.receiveSilentPacket(packet);
            }
        } finally {
            this.releasingPackets = false;
        }
        this.holdingPackets = false;
    }

    private void discardHeldPackets() {
        synchronized (this.heldPackets) {
            this.heldPackets.clear();
        }
        this.holdingPackets = false;
        this.heldTicks = 0;
        this.holdStartMs = 0L;
    }

    private boolean holdExpired() {
        return this.heldTicks >= MAX_HOLD_TICKS
                || this.holdStartMs > 0L && System.currentTimeMillis() - this.holdStartMs >= MAX_HOLD_MS;
    }

    private boolean isWorldChangePacket(Packet<?> packet) {
        return packet instanceof S01PacketJoinGame
                || packet instanceof S07PacketRespawn
                || packet instanceof S40PacketDisconnect;
    }

    private boolean isConnectionPacket(Packet<?> packet) {
        return packet instanceof S00PacketKeepAlive || packet instanceof S48PacketResourcePackSend;
    }

    private boolean isPassthroughPacket(Packet<?> packet) {
        return packet instanceof S02PacketChat
                || packet instanceof S45PacketTitle
                || this.isWorldUpdatePacket(packet)
                || this.isPlayerStatusPacket(packet)
                || this.isEntityPacket(packet)
                || this.isScoreboardPacket(packet)
                || this.isSoundPacket(packet);
    }

    private boolean isWorldUpdatePacket(Packet<?> packet) {
        return packet instanceof S21PacketChunkData
                || packet instanceof S22PacketMultiBlockChange
                || packet instanceof S23PacketBlockChange
                || packet instanceof S24PacketBlockAction
                || packet instanceof S25PacketBlockBreakAnim
                || packet instanceof S26PacketMapChunkBulk
                || packet instanceof S28PacketEffect
                || packet instanceof S35PacketUpdateTileEntity
                || packet instanceof S33PacketUpdateSign;
    }

    private boolean isEntityPacket(Packet<?> packet) {
        return packet instanceof S0CPacketSpawnPlayer
                || packet instanceof S0FPacketSpawnMob
                || packet instanceof S0EPacketSpawnObject
                || packet instanceof S10PacketSpawnPainting
                || packet instanceof S11PacketSpawnExperienceOrb
                || packet instanceof S2CPacketSpawnGlobalEntity
                || this.isOtherEntityVelocity(packet)
                || packet instanceof S13PacketDestroyEntities
                || packet instanceof S14PacketEntity
                || packet instanceof S18PacketEntityTeleport
                || packet instanceof S19PacketEntityHeadLook
                || packet instanceof S0BPacketAnimation
                || packet instanceof S0APacketUseBed
                || packet instanceof S1BPacketEntityAttach
                || packet instanceof S1CPacketEntityMetadata
                || packet instanceof S04PacketEntityEquipment
                || packet instanceof S1DPacketEntityEffect
                || packet instanceof S1EPacketRemoveEntityEffect
                || packet instanceof S20PacketEntityProperties
                || packet instanceof S19PacketEntityStatus
                || packet instanceof S0DPacketCollectItem;
    }

    private boolean isOtherEntityVelocity(Packet<?> packet) {
        if (!(packet instanceof S12PacketEntityVelocity velocity)) {
            return false;
        }
        return mc.thePlayer == null || velocity.getEntityID() != mc.thePlayer.getEntityId();
    }

    private boolean isPlayerStatusPacket(Packet<?> packet) {
        return packet instanceof S06PacketUpdateHealth
                || packet instanceof S1CPacketEntityMetadata
                || packet instanceof S1DPacketEntityEffect
                || packet instanceof S1EPacketRemoveEntityEffect
                || packet instanceof S20PacketEntityProperties
                || packet instanceof S19PacketEntityStatus;
    }

    private boolean isScoreboardPacket(Packet<?> packet) {
        return packet instanceof S3BPacketScoreboardObjective
                || packet instanceof S3CPacketUpdateScore
                || packet instanceof S3DPacketDisplayScoreboard
                || packet instanceof S3EPacketTeams
                || packet instanceof S38PacketPlayerListItem
                || packet instanceof S47PacketPlayerListHeaderFooter;
    }

    private boolean isSoundPacket(Packet<?> packet) {
        return packet instanceof S29PacketSoundEffect || packet instanceof S28PacketEffect;
    }

    private boolean isSelfKnockback(Packet<?> packet) {
        if (packet instanceof S12PacketEntityVelocity velocity && mc.thePlayer != null) {
            return velocity.getEntityID() == mc.thePlayer.getEntityId()
                    && (velocity.getMotionX() != 0 || velocity.getMotionY() != 0 || velocity.getMotionZ() != 0);
        }
        return false;
    }

    private boolean isExplosionKnockback(Packet<?> packet) {
        if (!(packet instanceof S27PacketExplosion explosion)) {
            return false;
        }
        double motionX = explosion.func_149149_c();
        double motionY = explosion.func_149144_d();
        double motionZ = explosion.func_149147_e();
        return motionX * motionX + motionY * motionY + motionZ * motionZ > EPSILON;
    }
}
