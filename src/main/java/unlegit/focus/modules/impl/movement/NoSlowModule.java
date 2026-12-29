package unlegit.focus.modules.impl.movement;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.BlinkComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.player.movement.ItemSlowdownEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.utilities.impl.client.NanoTimerUtils;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.InventoryUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

public class NoSlowModule extends Module {

    public NoSlowModule() {
        super("No Slow", "Prevents you from slowing down when using items", ModuleCategory.MOVEMENT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.FORCE_SPRINT);
    public static final NumberSetting itemMotion = number("Item Motion", 1, 0, 1, 0.05, () -> mode.getValue() == Mode.MOTION);
    public static final BoolSetting blinkIncomingPackets = bool("Blink Incoming Packets", false, () -> mode.getValue() == Mode.BLINK);

    // a bit more advanced names, but I like knowing what the mode does
    // instead of just "Vanilla" or "NCP" or "Grim" or "Hypixel" or whatever
    // and NO this was not AI generated, I came up with these names myself, so don't even try to say that

    private enum Mode {
        LEGIT_RELEASE("Legit Release"),
        LEGIT_SWAP_SLOT("Legit Swap Slot"),
        FORCE_SPRINT("Force Sprint"),
        LEGIT_STRAFE("Legit Strafe"),
        MOTION("Motion"),
        CANCEL("Cancel"),
        BLINK("Blink"),
        SWAP_SLOT("Swap Slot"),
        RELEASE_ITEM_USE("Release Item Use");

        private final String string;

        Mode(String string) {
            this.string = string;
        }

        public String toString() {
            return this.string;
        }
    }

    private static final double CYCLE_MS = 25.0;

    private boolean strafeRight = true;
    private boolean strafing;
    private long nextStrafeSwitch;

    private boolean blinkEnabled;
    private boolean slotSwapped;

    private final NanoTimerUtils clickTimer = new NanoTimerUtils();
    private boolean legitClickActive;
    private boolean rightClickState;

    public static double getLegitReleaseCycleMs() {
        return CYCLE_MS;
    }

    public static boolean isLegitReleaseActive() {
        if (Focus.INSTANCE == null) {
            return false;
        }
        NoSlowModule module = Focus.INSTANCE.getModuleManager().getModule(NoSlowModule.class);
        return module != null && module.isEnabled() && module.mode.getValue() == Mode.LEGIT_RELEASE;
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (getSuffix() != mode.getValue().toString())
            setSuffix(mode.getValue().toString());

        if (mode.getValue() != Mode.BLINK) {
            releaseBlink();
        }

        if (mode.getValue() != Mode.LEGIT_SWAP_SLOT) {
            restoreSlot();
        }

        if (mode.getValue() != Mode.LEGIT_RELEASE) {
            stopLegitClick();
        }

        if (canNoSlow() && mc.thePlayer.isUsingItem() && mode.getValue() != Mode.LEGIT_STRAFE && mode.getValue() != Mode.FORCE_SPRINT && mode.getValue() != Mode.LEGIT_RELEASE) {
            mc.thePlayer.setSprinting(MoveUtils.isMoving());
        }

        switch (mode.getValue()) {
            case LEGIT_RELEASE:
                updateLegitRelease();
                break;
            case BLINK:
                updateBlink();
                break;
            case LEGIT_SWAP_SLOT:
                if (canNoSlow() && mc.thePlayer.isUsingItem()) {
                    if (slotSwapped) {
                        restoreSlot();
                    } else {
                        SlotUtils.swap(mc.thePlayer.inventory.currentItem % 8 + 1, true);
                        slotSwapped = true;
                    }
                } else {
                    restoreSlot();
                }
                break;
            case SWAP_SLOT:
                if (canNoSlow() && mc.thePlayer.isUsingItem()) {
                    PacketUtils.sendSilentPacket(new C09PacketHeldItemChange(mc.thePlayer.inventory.currentItem % 8 + 1));
                    PacketUtils.sendSilentPacket(new C09PacketHeldItemChange(mc.thePlayer.inventory.currentItem));
                }
                break;
            case RELEASE_ITEM_USE:
                if (canNoSlow() && mc.thePlayer.isUsingItem()) {
                    PacketUtils.sendSilentPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.UP));
                }
                break;
            case LEGIT_STRAFE: {
                boolean active = canNoSlow() && mc.thePlayer.isUsingItem();
                if (active) {
                    long now = System.currentTimeMillis();
                    if (!strafing || now >= nextStrafeSwitch) {
                        strafeRight = strafing ? !strafeRight : strafeRight;
                        nextStrafeSwitch = now + 300 + (long) (Math.random() * 900);
                    }
                    strafing = true;
                    mc.gameSettings.keyBindRight.setPressed(strafeRight);
                    mc.gameSettings.keyBindLeft.setPressed(!strafeRight);
                } else if (strafing) {
                    strafing = false;
                    mc.gameSettings.keyBindRight.setPressed(isPhysicallyDown(mc.gameSettings.keyBindRight));
                    mc.gameSettings.keyBindLeft.setPressed(isPhysicallyDown(mc.gameSettings.keyBindLeft));
                }
                break;
            }
        }
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (mode.getValue() != Mode.BLINK) {
            return;
        }

        Packet packet = event.getPacket();
        if (packet instanceof C07PacketPlayerDigging) {
            if (((C07PacketPlayerDigging) packet).getStatus() == C07PacketPlayerDigging.Action.RELEASE_USE_ITEM) {
                safeDisable();
            }
        } else if (!blinkEnabled && packet instanceof C08PacketPlayerBlockPlacement && isHoldingFood()) {
            startBlink();
            event.setCancelled(true);
            PacketUtils.sendSilentPacket(packet);
        }
    }

    @EventLink
    public void onItemSlowdownEvent(ItemSlowdownEvent event) {
        if (canNoSlow()) {
            switch (mode.getValue()) {
                case MOTION:
                    event.setForwardMultiplier(itemMotion.getValue().floatValue());
                    event.setStrafeMultiplier(itemMotion.getValue().floatValue());
                    break;
                case BLINK:
                    if (isHoldingFood())
                        event.setCancelled(true);
                    break;
                case CANCEL:
                case SWAP_SLOT:
                case RELEASE_ITEM_USE:
                    event.setCancelled(true);
                    break;
            }
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        safeDisable();
    }

    private boolean isLegitBlocking() {
        if (Focus.INSTANCE == null) return false;
        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        if (aura == null || !aura.isEnabled() || aura.target == null) return false;
        if (aura.mc == null || aura.mc.thePlayer == null) return false;
        return aura.autoBlock.getValue() == KillAuraModule.AutoBlock.LEGIT
                && aura.autoBlocking
                && InventoryUtils.isHoldingSword()
                && aura.mc.thePlayer.getDistanceToEntity(aura.target) <= aura.blockDistance.getValue().floatValue()
                && isHoldingSword();
    }

    private void updateLegitRelease() {
        if (!isEnabled() || mc == null || mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) {
            stopLegitClick();
            return;
        }

        boolean auraManaged = isLegitBlocking();
        boolean shouldSpam = isHoldingSword() && (auraManaged || (canNoSlow() && isPhysicallyDown(mc.gameSettings.keyBindUseItem)));
        if (!shouldSpam) {
            stopLegitClick();
            return;
        }

        if (!legitClickActive) {
            legitClickActive = true;
            rightClickState = true;
            clickTimer.reset();
            applyRightClickState(true);
            return;
        }

        if (clickTimer.getTimeExact() >= CYCLE_MS) {
            clickTimer.reset();
            rightClickState = !rightClickState;
            applyRightClickState(rightClickState);
        }
    }

    private void applyRightClickState(boolean pressed) {
        if (mc == null || mc.gameSettings == null) {
            return;
        }
        int keyCode = mc.gameSettings.keyBindUseItem.getKeyCode();
        KeyBinding.setKeyBindState(keyCode, pressed);
        mc.gameSettings.keyBindUseItem.setPressed(pressed);
        if (pressed) {
            KeyBinding.onTick(keyCode);
        }
    }

    private void stopLegitClick() {
        if (!legitClickActive && !rightClickState) {
            return;
        }
        legitClickActive = false;
        rightClickState = false;
        if (mc != null && mc.gameSettings != null) {
            int keyCode = mc.gameSettings.keyBindUseItem.getKeyCode();
            boolean physical = isPhysicallyDown(mc.gameSettings.keyBindUseItem);
            KeyBinding.setKeyBindState(keyCode, physical);
            mc.gameSettings.keyBindUseItem.setPressed(physical);
        }
    }

    private void updateBlink() {
        if (mc.thePlayer.isUsingItem() && isHoldingFood()) {
            startBlink();
            if (mc.thePlayer.itemInUseCount < -1) {
                mc.gameSettings.keyBindUseItem.setPressed(false);
            }
        } else {
            safeDisable();
        }
    }

    private void startBlink() {
        BlinkComponent.enable(blinkIncomingPackets.getValue());
        blinkEnabled = true;
    }

    private boolean isHoldingFood() {
        return mc.thePlayer.getHeldItem() != null && mc.thePlayer.getHeldItem().getItem() instanceof ItemFood;
    }

    private boolean isHoldingSword() {
        return mc.thePlayer.getHeldItem() != null && mc.thePlayer.getHeldItem().getItem() instanceof ItemSword;
    }

    private boolean isPhysicallyDown(KeyBinding key) {
        int code = key.getKeyCode();
        if (code > 0) return Keyboard.isKeyDown(code);
        if (code < 0) return Mouse.isButtonDown(code + 100);
        return false;
    }

    private boolean canNoSlow() {
        if (mc.thePlayer.getHeldItem() == null || !MoveUtils.isMoving()) return false;
        if (mc.thePlayer.getHeldItem().getItem() instanceof ItemFood || mc.thePlayer.getHeldItem().getItem() instanceof ItemSword || mc.thePlayer.getHeldItem().getItem() instanceof ItemBow || mc.thePlayer.getHeldItem().getItem() instanceof ItemPotion)
            return true;
        return false;
    }

    // apparently a lot of servers that use via version don't check for sprinting on item use or attack when < 1.9+ which IS NOT able to be done
    // on 1.8x clients (unless lag is in the context) this means you can sprint after attacking or using an item without any flags for some reason
    public static boolean canSprintCancel() {
        if (Focus.INSTANCE == null) {
            return false;
        }
        NoSlowModule module = Focus.INSTANCE.getModuleManager().getModule(NoSlowModule.class);
        return module != null && module.isEnabled() && RotationUtils.canSprintWithRotations() && module.mode.getValue() != Mode.LEGIT_STRAFE && module.mode.getValue() != Mode.LEGIT_SWAP_SLOT && module.mode.getValue() != Mode.LEGIT_RELEASE;
    }

    private void releaseBlink() {
        if (blinkEnabled) {
            blinkEnabled = false;
            if (BlinkComponent.isEnabled()) {
                BlinkComponent.disable();
            }
        }
    }

    private void restoreSlot() {
        if (slotSwapped) {
            slotSwapped = false;
            SlotUtils.swapBack();
        }
    }

    private void safeDisable() {
        releaseBlink();
        restoreSlot();
        stopLegitClick();
    }

    @Override
    public void onDisable() {
        safeDisable();
    }
}