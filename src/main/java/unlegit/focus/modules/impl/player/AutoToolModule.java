package unlegit.focus.modules.impl.player;

import net.minecraft.block.Block;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.utilities.impl.player.SlotUtils;

public class AutoToolModule extends Module {
    public AutoToolModule() {
        super("Auto Tool", "Automatically switches to the best tool for situations", ModuleCategory.PLAYER);
    }

    public static final BoolSetting sneakOnly = bool("Sneak Only", false);
    public static final ModeSetting<SwapMode> swapMode = mode("Swap Mode", SwapMode.NORMAL);
    public static final BoolSetting swapBack = bool("Swap Back", false, () -> swapMode.getValue() == SwapMode.NORMAL);


    public enum SwapMode {
        NORMAL("Normal"), NON_VISUAL("Non Visual");
        public final String name;

        SwapMode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static boolean shouldSwap = true;
    private boolean isSwappingState = false;

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (!shouldStorageSwapValid()) {
            restoreIfNeeded();
            return;
        }

        BedNukerModule bedNuker = Focus.INSTANCE.getModuleManager().getModule(BedNukerModule.class);
        BlockPos bedTarget = bedNuker != null && bedNuker.isEnabled() ? bedNuker.getBreakPos() : null;

        if (bedTarget != null) {
            int itemToUse = getBestToolSlot(bedTarget);
            if (itemToUse != -1) {
                applySwap(itemToUse);
                SlotUtils.lock(itemToUse);
                return;
            }
        }

        SlotUtils.unlock();

        if (mc.objectMouseOver != null) {
            if (mc.gameSettings.keyBindAttack.isKeyDown() && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
                BlockPos pos = mc.objectMouseOver.getBlockPos();
                if (pos != null) {
                    // hi @macncheese I did the thing I love you.
                    if (mc.theWorld.getBlockState(pos).getBlock() instanceof BlockEnderChest) return;
                    int itemToUse = getBestToolSlot(pos);
                    if (itemToUse != -1) {
                        applySwap(itemToUse);
                        return;
                    }
                }
            } else if (Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class).isEnabled() && KillAuraModule.target != null && KillAuraModule.canAttack) {
                int itemToUse = getBestSwordSlot();
                if (itemToUse != -1) {
                    applySwap(itemToUse);
                    return;
                }
            }
        }

        restoreIfNeeded();
    }

    private void applySwap(int slot) {
        boolean server = swapMode.getValue() == SwapMode.NON_VISUAL;
        boolean restore = swapBack.getValue() || server;
        if (restore && SlotUtils.isLocked(slot)) return;
        if (mc.thePlayer.inventory.currentItem != slot || (!restore && SlotUtils.isActive())) {
            SlotUtils.swap(slot, server, restore);
        }
        isSwappingState = restore;
    }

    private void restoreIfNeeded() {
        if (isSwappingState) {
            SlotUtils.swapBack();
            isSwappingState = false;
        }
    }

    private boolean shouldStorageSwapValid() {
        if (mc.thePlayer == null || mc.theWorld == null || !shouldSwap) {
            return false;
        }
        if (sneakOnly.getValue() && !mc.thePlayer.isSneaking()) {
            return false;
        }
        if (mc.thePlayer != null && mc.thePlayer.isUsingItem() && mc.thePlayer.getItemInUse().getItem() != null && mc.thePlayer.getItemInUse().getItem() instanceof ItemFood) {
            return false;
        }
        return true;
    }

    @Override
    public void onDisable() {
        SlotUtils.unlock();
        restoreIfNeeded();
        super.onDisable();
    }

    private int getBestToolSlot(BlockPos pos) {
        Block block = mc.theWorld.getBlockState(pos).getBlock();

        float bestStr = 1.0F;
        int itemToUse = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack itemStack = mc.thePlayer.inventory.mainInventory[i];
            if (itemStack == null) continue;

            if (itemStack.getStrVsBlock(block) > bestStr) {
                bestStr = itemStack.getStrVsBlock(block);
                itemToUse = i;
            }
        }

        return itemToUse;
    }

    private int getBestSwordSlot() {
        float bestStr = 0.0F;
        int itemToUse = -1;

        for (int i = 0; i < 9; i++) {
            ItemStack itemStack = mc.thePlayer.inventory.mainInventory[i];
            if (itemStack == null) continue;

            if (!(itemStack.getItem() instanceof ItemSword)) continue;

            ItemSword item = (ItemSword) itemStack.getItem();
            if (item.attackDamage > bestStr) {
                bestStr = item.attackDamage;
                itemToUse = i;
            }
        }

        return itemToUse;
    }
}
