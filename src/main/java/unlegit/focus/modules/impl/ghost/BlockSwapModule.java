package unlegit.focus.modules.impl.ghost;

import net.minecraft.block.Block;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.*;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.player.BlockUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.ScaffoldUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

import java.util.Set;

public class BlockSwapModule extends Module {

    private static final Set<Class<? extends Item>> EXCLUDED_ITEM_TYPES = Set.of(
            ItemBlock.class,
            ItemArmor.class,
            ItemFood.class,
            ItemPotion.class,
            ItemBow.class,
            ItemEnderPearl.class,
            ItemEnderEye.class,
            ItemExpBottle.class,
            ItemBucket.class,
            ItemFishingRod.class,
            ItemFlintAndSteel.class,
            ItemShears.class,
            ItemSnowball.class,
            ItemEgg.class,
            ItemSkull.class,
            ItemMinecart.class,
            ItemBoat.class,
            ItemFirework.class,
            ItemEditableBook.class,
            ItemWritableBook.class,
            ItemReed.class,
            ItemLilyPad.class,
            ItemMap.class,
            ItemLead.class,
            ItemArmorStand.class,
            ItemRecord.class,
            ItemSign.class
    );

    public BlockSwapModule() {
        super("Block Swap", "Swaps to a block in your hotbar while right clicking a block and moving", ModuleCategory.GHOST);
    }

    private boolean swapped;
    private boolean pending;

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) {
            release();
            restore();
            return;
        }

        if (!isUseHeld()) {
            pending = false;
            restore();
            return;
        }

        if (pending) {
            release();
            return;
        }

        if (swapped
                || !MoveUtils.isMoving()
                || !isLookingAtBlock()
                || isHoldingExcludedItem()
                || mc.thePlayer.isUsingItem()) {
            return;
        }

        int slot = ScaffoldUtils.getBlockSlot();
        if (slot == -1) {
            return;
        }

        SlotUtils.swap(slot, true);
        swapped = true;
        pending = true;

        KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), false);
        while (mc.gameSettings.keyBindUseItem.isPressed()) {
        }
    }

    private boolean isUseHeld() {
        int code = mc.gameSettings.keyBindUseItem.getKeyCode();
        return code < 0 ? Mouse.isButtonDown(code + 100) : Keyboard.isKeyDown(code);
    }

    private boolean isLookingAtBlock() {
        MovingObjectPosition hit = mc.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        Block block = mc.theWorld.getBlockState(hit.getBlockPos()).getBlock();
        return !BlockUtils.isInteractable(block);
    }

    private boolean isHoldingExcludedItem() {
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null || held.getItem() == null) {
            return false;
        }

        Item item = held.getItem();
        for (Class<? extends Item> type : EXCLUDED_ITEM_TYPES) {
            if (type.isInstance(item)) {
                return true;
            }
        }
        return false;
    }

    private void release() {
        if (!pending) {
            return;
        }
        pending = false;
        if (isUseHeld()) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindUseItem.getKeyCode(), true);
        }
    }

    private void restore() {
        if (!swapped) {
            return;
        }
        SlotUtils.swapBack();
        swapped = false;
    }

    @Override
    public void onDisable() {
        if (mc.thePlayer != null) {
            release();
        }
        pending = false;
        restore();
        super.onDisable();
    }
}