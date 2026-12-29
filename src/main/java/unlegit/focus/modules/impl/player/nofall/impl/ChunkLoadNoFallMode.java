package unlegit.focus.modules.impl.player.nofall.impl;

import net.minecraft.block.Block;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.BlockPos;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class ChunkLoadNoFallMode extends NoFallMode {

    private boolean fakeUnloaded;

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (fakeUnloaded) {
            mc.thePlayer.motionY = 0.0D;

            event.setOnGround(false);
            event.setPosY(event.getPosY() - 0.098F);
            mc.thePlayer.setPositionAndUpdate(mc.thePlayer.posX, event.getPosY(), mc.thePlayer.posZ);

            return;
        }

        if (mc.thePlayer.motionY > 0.0D || mc.realFallDistance <= 3.0F) {
            return;
        }

        final Block nextBlock = PlayerUtils.block(new BlockPos(
                event.getPosX(),
                event.getPosY() + mc.thePlayer.motionY,
                event.getPosZ()
        ));

        if (nextBlock.getMaterial().isSolid()) {
            mc.realFallDistance = 0.0F;
            fakeUnloaded = true;
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        fakeUnloaded = false;
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null) return;

        if (event.getPacket() instanceof S08PacketPlayerPosLook && mc.thePlayer.onGround)
            fakeUnloaded = false;
    }
}
