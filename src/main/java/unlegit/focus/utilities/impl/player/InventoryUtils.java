package unlegit.focus.utilities.impl.player;

import net.minecraft.block.*;
import net.minecraft.init.Items;
import net.minecraft.item.*;
import unlegit.focus.utilities.Utility;

import java.util.Arrays;
import java.util.List;

public class InventoryUtils extends Utility {
    private static final List<Item> WHITELISTED_ITEMS = Arrays.asList(Items.fishing_rod, Items.water_bucket, Items.bucket, Items.arrow, Items.bow, Items.snowball, Items.egg, Items.ender_pearl);

    public static int getBlockSlot(Block block) {
        for (int i = 0; i < 9; i++) {
            final ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() instanceof ItemBlock) {
                if (stack.getItem() instanceof ItemBlock itemBlock && itemBlock.getBlock() == block) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static int getItemSlot(Item item) {
        for (int i = 0; i < 9; i++) {
            final ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == item) {
                return i;
                }
            }
        return -1;
    }

    public static boolean isHoldingSword() {
        final ItemStack stack;
        return (stack = mc.thePlayer.getCurrentEquippedItem()) != null && stack.getItem() instanceof ItemSword;
    }

    public static boolean isWorthStealing(final ItemStack stack) {
        final Item item = stack.getItem();

        if (item instanceof ItemPotion potion) {
            return ItemPotion.isSplash(stack.getMetadata()) && PlayerUtils.isGoodPotion(potion.getEffects(stack).get(0).getPotionID());
        }

        if (item instanceof ItemBlock) {
            final Block block = ((ItemBlock) item).getBlock();
            if (block instanceof BlockGlass || block instanceof BlockStainedGlass || (block.isFullBlock() && !(block instanceof ITileEntityProvider || block instanceof BlockContainer || block instanceof BlockTNT || block instanceof BlockSlime || block instanceof BlockFalling))) {
                return true;
            }
        }

        return item instanceof ItemSword ||
                item instanceof ItemTool ||
                item instanceof ItemArmor ||
                item instanceof ItemFood ||
                WHITELISTED_ITEMS.contains(item);
    }
}
