package unlegit.focus.modules.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;
import unlegit.focus.Focus;
import unlegit.focus.components.ComponentHandler;
import unlegit.focus.components.impl.StasisComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;

import java.util.Objects;

public class CriticalsModule extends Module {

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.PACKET);
    public static final NumberSetting editDelay = number("Edit Delay", 500, 0, 1000, 50, () -> mode.getValue() == Mode.EDIT);

    private static final double[] EDIT_OFFSETS = {5.0E-4, 1.0E-4};

    private Packet<?> lastAttack;
    private boolean editAttacked;
    private int editTicks;
    private long lastEditCrit;
    private int rewoundTicks;
    private boolean stasisActive;
    private int stasisReenableTick;

    public CriticalsModule() {
        super("Criticals", "Makes your attacks critical hits.", ModuleCategory.COMBAT);
    }

    public enum Mode {
        PACKET("Packet"),
        EDIT("Edit"),
        NO_GROUND("No Ground"),
        INTAVE_LOW_HOP("Intave Low Hop"),
        REWOUND("Rewound"),
        STASIS("Stasis");

        private final String string;

        Mode(String string) {
            this.string = string;
        }

        public String toString() {
            return this.string;
        }
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }
        if (mode.getValue() == Mode.STASIS) {
            updateStasis();
        } else if (this.stasisActive) {
            disableStasis();
        }
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null || !isEdit()) {
            return;
        }

        if (mc.thePlayer.onGround && editAttacked) {
            editTicks++;

            switch (editTicks) {
                case 1:
                    event.setPosY(event.getPosY() + EDIT_OFFSETS[0]);
                    break;
                case 2:
                    event.setPosY(event.getPosY() + EDIT_OFFSETS[1]);
                    editAttacked = false;
                    break;
            }

            event.setOnGround(false);
        } else {
            editAttacked = false;
            editTicks = 0;
        }
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (isSetOnGround() && !Objects.requireNonNull(Focus.INSTANCE.getModuleManager().getModule(FlightModule.class)).isEnabled()) {
            if (event.getPacket() instanceof C03PacketPlayer) {
                ((C03PacketPlayer) event.getPacket()).onGround = false;
            }
        }

        Packet<?> packet2 = event.getPacket();

        if (isEdit()) {
            if (packet2 instanceof C02PacketUseEntity attack) {
                handleEditAttack(attack);
            }
            return;
        }

        if (packet2 instanceof C02PacketUseEntity packet) {
            if (packet.getAction() == C02PacketUseEntity.Action.ATTACK && mc.thePlayer.isCollidedVertically) {
                if (packet == lastAttack)
                    return;
                lastAttack = packet;
                if (Focus.INSTANCE.getModuleManager().isEnabled(SpeedModule.class))
                    return;
                doCrits();
            }
        }
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onRewoundPacket(ClientPacketEvent event) {
        if (mc.thePlayer == null || mode.getValue() != Mode.REWOUND) return;
        if (!(event.getPacket() instanceof C03PacketPlayer packet)) return;

        rewoundTicks = mc.thePlayer.onGround && mc.thePlayer.posY <= mc.thePlayer.prevPosY ? rewoundTicks + 1 : 0;

        switch (rewoundTicks) {
            case 0:
            case 1:
                return;
            case 2:
                if (packet.moving) packet.y += 0.003D;
                break;
            default:
                if (packet.moving) packet.y += Math.max(0.001D - 1e-10D * rewoundTicks, 0.0D);
                break;
        }

        packet.onGround = false;
    }

    @EventLink
    public void onAttack(AttackEvent event) {
        if (mode.getValue() == Mode.STASIS && this.stasisActive) {
            disableStasis();
            this.stasisReenableTick = mc.thePlayer.ticksExisted + 1;
        }
        if (mode.getValue() == Mode.INTAVE_LOW_HOP) {
            if (!mc.playerController.getIsHittingBlock()
                    && !mc.thePlayer.isOnLadder()
                    && !mc.thePlayer.isInWater()
                    && !mc.thePlayer.isPotionActive(Potion.blindness)
                    && mc.thePlayer.ridingEntity == null
                    && mc.thePlayer.onGround
                    && !mc.thePlayer.isBurning()
                    && mc.thePlayer.hurtTime != 10
                    && mc.thePlayer.hurtTime != 9) {
                mc.thePlayer.motionY = 0.085;
            }
        }
    }

    private void handleEditAttack(C02PacketUseEntity packet) {
        if (packet.getAction() != C02PacketUseEntity.Action.ATTACK) return;
        if (!mc.thePlayer.onGround || mc.thePlayer.isOnLadder()) return;

        long now = System.currentTimeMillis();
        if (now - lastEditCrit < editDelay.getValue().longValue()) return;

        Entity target = packet.getEntityFromWorld(mc.theWorld);
        if (target == null) return;

        mc.thePlayer.onCriticalHit(target);
        lastEditCrit = now;
        editAttacked = true;
    }

    private boolean isEdit() {
        return mode.getValue() == Mode.EDIT;
    }

    private boolean isPacket() {
        return mode.getValue() == Mode.PACKET;
    }

    private boolean isSetOnGround() {
        return mode.getValue() == Mode.NO_GROUND;
    }

    private void updateStasis() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            disableStasis();
            return;
        }
        if (this.stasisActive) {
            if (mc.thePlayer.onGround) {
                disableStasis();
            }
            return;
        }
        if (!mc.thePlayer.onGround
                && mc.thePlayer.fallDistance > 0.0F
                && mc.thePlayer.ticksExisted >= this.stasisReenableTick) {
            StasisComponent stasis = ComponentHandler.getStasisComponent();
            if (stasis != null) {
                stasis.setHypixelMode(true);
                stasis.setShiftPlaceThroughWalls(false);
                stasis.enable();
                this.stasisActive = true;
            }
        }
    }

    private void disableStasis() {
        this.stasisActive = false;
        StasisComponent stasis = ComponentHandler.getStasisComponent();
        if (stasis != null) {
            stasis.disable();
        }
    }

    private void doCrits() {
        if (mc.getCurrentServerData() != null && (mc.getCurrentServerData().serverIP.toLowerCase().contains(".hypixel.net") || mc.getCurrentServerData().serverIP.equalsIgnoreCase("hypixel.net")))
            return;
        if (isPacket()) {
            for (double offset : new double[]{0.0625101D, 0.0, 0.0000101D, 0})
                PacketUtils.sendPacket(new C03PacketPlayer.C04PacketPlayerPosition(mc.thePlayer.posX,
                        mc.thePlayer.posY + offset, mc.thePlayer.posZ, false));
        }
    }

    @Override
    public void onEnable() {
        lastAttack = null;
        editAttacked = false;
        editTicks = 0;
        lastEditCrit = 0L;
        rewoundTicks = 0;
        stasisActive = false;
        stasisReenableTick = 0;
        if (isSetOnGround() && MoveUtils.canJump())
            mc.thePlayer.jump();
    }

    @Override
    public void onDisable() {
        editAttacked = false;
        editTicks = 0;
        rewoundTicks = 0;
        disableStasis();
        super.onDisable();
    }
}