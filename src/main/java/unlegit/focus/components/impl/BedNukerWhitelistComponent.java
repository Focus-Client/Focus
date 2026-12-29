package unlegit.focus.components.impl;

import net.minecraft.block.BlockBed;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;

import java.util.ArrayList;
import java.util.List;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public final class BedNukerWhitelistComponent {
    private static final int SCAN_COOLDOWN_TICKS = 20;
    private static final List<BlockPos> WHITELISTED = new ArrayList<>();

    private static boolean scanning = true;
    private static int scanCooldown;

    public static boolean isWhitelisted(BlockPos pos) {
        for (BlockPos whitelisted : WHITELISTED) {
            if (whitelisted.distanceTo(pos) < 1.5) {
                return true;
            }
        }
        return false;
    }

    @EventLink
    public void onPlayerTick(PreUpdateEvent event) {
        if (!scanning || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (scanCooldown > 0) {
            scanCooldown--;
            return;
        }

        scanCooldown = SCAN_COOLDOWN_TICKS;

        BlockPos bed = findBed(16);
        if (bed == null) {
            return;
        }

        WHITELISTED.clear();
        WHITELISTED.add(bed);

        for (EnumFacing facing : EnumFacing.VALUES) {
            WHITELISTED.add(bed.offset(facing));
        }

        scanning = false;
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (event.getPacket() instanceof S02PacketChat packet
                && packet.getChatComponent().getUnformattedText().contains("Protect your bed")) {
            reset();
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
        WHITELISTED.clear();
        scanning = true;
        scanCooldown = 0;
    }

    private static BlockPos findBed(int distance) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return null;
        }

        int px = MathHelper.floor_double(mc.thePlayer.posX);
        int py = MathHelper.floor_double(mc.thePlayer.posY);
        int pz = MathHelper.floor_double(mc.thePlayer.posZ);

        for (int dx = -distance; dx < distance; dx++) {
            for (int dy = -distance; dy < distance; dy++) {
                for (int dz = -distance; dz < distance; dz++) {
                    BlockPos pos = new BlockPos(px + dx, py + dy, pz + dz);
                    if (mc.theWorld.getBlockState(pos).getBlock() instanceof BlockBed) {
                        return pos;
                    }
                }
            }
        }

        return null;
    }
}
