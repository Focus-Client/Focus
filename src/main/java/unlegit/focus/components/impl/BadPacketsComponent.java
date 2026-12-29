package unlegit.focus.components.impl;

import net.minecraft.network.Packet;
import net.minecraft.network.play.client.*;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.GameStopEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;

import static net.minecraft.network.play.client.C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT;

public final class BadPacketsComponent {
    private static boolean slot;
    private static boolean attack;
    private static boolean swing;
    private static boolean block;
    private static boolean inventory;
    private static boolean use;
    private static boolean release;

    public static boolean all() {
        return slot || attack || swing || block || inventory;
    }

    public static boolean bad() {
        return bad(true, true, true, true, true);
    }

    public static boolean bad(boolean slot, boolean attack, boolean swing, boolean block, boolean inventory) {
        return (BadPacketsComponent.slot && slot)
                || (BadPacketsComponent.attack && attack)
                || (BadPacketsComponent.swing && swing)
                || (BadPacketsComponent.block && block)
                || (BadPacketsComponent.inventory && inventory);
    }

    public static boolean isSlot() {
        return slot;
    }

    public static boolean isAttack() {
        return attack;
    }

    public static boolean isSwing() {
        return swing;
    }

    public static boolean isBlock() {
        return block;
    }

    public static boolean isUse() {
        return use;
    }

    public static boolean isRelease() {
        return release;
    }

    public static boolean isInventory() {
        return inventory;
    }

    @EventLink(value = EventPriority.VERY_HIGH)
    public void onClientPacket(ClientPacketEvent event) {
        Packet<?> packet = event.getPacket();

        if (packet instanceof C09PacketHeldItemChange) {
            slot = true;
        } else if (packet instanceof C0APacketAnimation) {
            swing = true;
        } else if (packet instanceof C02PacketUseEntity) {
            attack = true;
        } else if (packet instanceof C08PacketPlayerBlockPlacement) {
            block = true;
            use = true;
        } else if (packet instanceof C07PacketPlayerDigging digging) {
            block = true;
            release = digging.getStatus() == C07PacketPlayerDigging.Action.RELEASE_USE_ITEM;
        } else if (packet instanceof C0EPacketClickWindow
                || (packet instanceof C16PacketClientStatus status && status.getStatus() == OPEN_INVENTORY_ACHIEVEMENT)
                || packet instanceof C0DPacketCloseWindow) {
            inventory = true;
        } else if (packet instanceof C03PacketPlayer) {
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

    public static void reset() {
        slot = false;
        swing = false;
        attack = false;
        block = false;
        inventory = false;
        use = false;
        release = false;
    }
}
