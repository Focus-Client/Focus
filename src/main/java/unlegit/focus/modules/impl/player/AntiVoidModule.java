package unlegit.focus.modules.impl.player;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.TimerUtils;

public class AntiVoidModule extends Module {

    public AntiVoidModule() {
        super("Anti Void", "Prevents you from falling into the void", ModuleCategory.PLAYER);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.SET_BACK);
    public static final BoolSetting voidOnly = bool("Void Only", true);
    public static final NumberSetting height = number("Height", 4.0, 1.0, 10.0, 1.0);

    private Vec3 lastSafePos;
    private final TimerUtils voidTimer = new TimerUtils();
    private final TimerUtils safePosTimer = new TimerUtils();

    private boolean freezing;

    public enum Mode {
        SET_BACK("Set Back"),
        PACKET("Packet"),
        LAG("Lag");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    @Override
    public void onEnable() {
        lastSafePos = null;
        super.onEnable();
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        lastSafePos = null;
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        if (mc.thePlayer == null) {
            return;
        }

        if (freezing) {
            mc.thePlayer.motionX = 0.0;
            mc.thePlayer.motionY = 0.0;
            mc.thePlayer.motionZ = 0.0;
        }

        if (mc.thePlayer.onGround && mc.thePlayer.isCollidedVertically && !isOnEdge()) {
            lastSafePos = new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
            safePosTimer.reset();
        }

        if (mode.getValue() == Mode.LAG
                && (!voidOnly.getValue() || isOverVoid())
                && lastSafePos != null
                && mc.thePlayer.posY - lastSafePos.yCoord < -height.getValue()
                && mc.thePlayer.ticksExisted % 5 == 0) {
            mc.thePlayer.setPosition(lastSafePos.xCoord, lastSafePos.yCoord, lastSafePos.zCoord);
            voidTimer.reset();
        }
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (mc.thePlayer != null) {
            if (event.getPacket() instanceof C03PacketPlayer && (!voidOnly.getValue() || isOverVoid()) && mode.getValue() == Mode.LAG) {
                event.setCancelled(true);
            }
        }
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer != null) {
            if (event.getPacket() instanceof S08PacketPlayerPosLook) {
                if (freezing) {
                    mc.thePlayer.fallDistance = 0.0F;
                }
            }
        }
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null) {
            return;
        }

        freezing = false;
        if (mc.thePlayer.fallDistance > height.getValue()
                && !mc.thePlayer.onGround
                && !mc.thePlayer.isCollidedVertically
                && (!voidOnly.getValue() || isOverVoid())) {
            if (mode.getValue() == Mode.SET_BACK) {
                if (lastSafePos != null) {
                    mc.thePlayer.setPosition(lastSafePos.xCoord, lastSafePos.yCoord, lastSafePos.zCoord);
                }
            } else if (mode.getValue() != Mode.LAG) {
                if (lastSafePos != null) {
                    event.setPosY(event.getPosY() + 3.0);
                } else if (voidTimer.hasTimeElapsed(1000.0)) {
                    event.setPosZ(event.getPosZ() + 25.0);
                    event.setOnGround(false);
                    mc.thePlayer.fallDistance = 0.0F;
                    voidTimer.reset();
                }
            }
        }
    }

    private boolean isOverVoid() {
        double d = mc.thePlayer.posX - mc.thePlayer.prevPosX;
        double e = mc.thePlayer.posZ - mc.thePlayer.prevPosZ;
        double d2 = MathHelper.sqrt_double(d * d + e * e);
        double d3 = d2 / 0.05F;

        for (double d4 = 0.0; d4 < d3 - 1.0; d4 += 0.2) {
            double d5 = -Math.sin(Math.toRadians(mc.thePlayer.rotationYaw));
            double d6 = Math.cos(Math.toRadians(mc.thePlayer.rotationYaw));
            double d7 = mc.thePlayer.movementInput.moveForward * d4 * d5 + mc.thePlayer.movementInput.moveStrafe * d4 * d6;
            double d8 = mc.thePlayer.movementInput.moveForward * d4 * d6 - mc.thePlayer.movementInput.moveStrafe * d4 * d5;

            for (int i = -7; i < 0; i++) {
                Block block = mc.theWorld.getBlockState(new BlockPos(mc.thePlayer.posX + d7, mc.thePlayer.posY + i, mc.thePlayer.posZ + d8)).getBlock();
                Block block2 = mc.theWorld.getBlockState(new BlockPos(mc.thePlayer.posX + d7, mc.thePlayer.posY + i, mc.thePlayer.posZ + d8)).getBlock();
                if (block != Blocks.air || block2 != Blocks.air) {
                    return false;
                }
            }
        }

        return notAir()
                && !mc.thePlayer.isCollidedVertically
                && !mc.thePlayer.onGround
                && mc.thePlayer.fallDistance > 0.0F
                && this.lastSafePos != null;
    }

    public static boolean isOnEdge() {
        double d = mc.thePlayer.motionX;
        double e = mc.thePlayer.motionY;
        double d2 = mc.thePlayer.motionZ;
        double d3 = d;
        double d4 = d2;
        double d5 = d3;
        double d6 = d4;
        double d7 = 0.05;

        while (d != 0.0 && mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(d, -1.0, 0.0)).isEmpty()) {
            if (d < d7 && d >= -d7) {
                d = 0.0;
            } else if (d > 0.0) {
                d -= d7;
            } else {
                d += d7;
            }
        }

        while (d2 != 0.0 && mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(0.0, -1.0, d2)).isEmpty()) {
            if (d2 < d7 && d2 >= -d7) {
                d2 = 0.0;
            } else if (d2 > 0.0) {
                d2 -= d7;
            } else {
                d2 += d7;
            }
        }

        while (
                d != 0.0
                        && d2 != 0.0
                        && mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(d, -1.0, d2)).isEmpty()
        ) {
            if (d < d7 && d >= -d7) {
                d = 0.0;
            } else if (d > 0.0) {
                d -= d7;
            } else {
                d += d7;
            }

            if (d2 < d7 && d2 >= -d7) {
                d2 = 0.0;
            } else if (d2 > 0.0) {
                d2 -= d7;
            } else {
                d2 += d7;
            }
        }

        return d5 != d || d6 != d2;
    }

    public static boolean notAir() {
        for (double d = (int) mc.thePlayer.posY; d >= 0.0; d--) {
            Block block = mc.theWorld.getBlockState(new BlockPos(mc.thePlayer.posX, d, mc.thePlayer.posZ)).getBlock();
            if (block != Blocks.air) {
                return false;
            }
        }

        return true;
    }

}