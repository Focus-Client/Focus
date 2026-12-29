package unlegit.focus.utilities.impl.player;

import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import unlegit.focus.utilities.Utility;

import java.util.Arrays;
import java.util.List;

public class BlockUtils extends Utility {

    public static final List<Block> blacklist = Arrays.asList(Blocks.enchanting_table, Blocks.chest, Blocks.ender_chest,
            Blocks.trapped_chest, Blocks.anvil, Blocks.sand, Blocks.web, Blocks.torch,
            Blocks.crafting_table, Blocks.furnace, Blocks.waterlily, Blocks.dispenser,
            Blocks.stone_pressure_plate, Blocks.wooden_pressure_plate, Blocks.noteblock,
            Blocks.dropper, Blocks.tnt, Blocks.standing_banner, Blocks.wall_banner, Blocks.redstone_torch);

    public static Block block(double x, double y, double z) {
        return mc.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock();
    }

    public static Block block(BlockPos blockPos) {
        return mc.theWorld.getBlockState(blockPos).getBlock();
    }

    public static Block blockRelativeToPlayer(double offsetX, double offsetY, double offsetZ) {
        return block(mc.thePlayer.posX + offsetX, mc.thePlayer.posY + offsetY, mc.thePlayer.posZ + offsetZ);
    }

    public static int findBlock() {
        for (int i = 36; i < 45; i++) {
            final ItemStack item = mc.thePlayer.inventoryContainer.getSlot(i).getStack();

            if (item != null && item.getItem() instanceof ItemBlock && item.stackSize > 0) {
                final Block block = ((ItemBlock) item.getItem()).getBlock();

                if ((block.isFullBlock() || block instanceof BlockGlass
                        || block instanceof BlockStainedGlass || block instanceof BlockTNT)
                        && !blacklist.contains(block)) {
                    return i - 36;
                }
            }
        }

        return -1;
    }

    public static boolean isReplaceable(BlockPos p) {
        return blockAt(p).isReplaceable(mc.theWorld, p);
    }

    public static Block blockAt(BlockPos p) {
        return mc.theWorld.getBlockState(p).getBlock();
    }

    public static boolean isInteractable(BlockPos p) {
        return isInteractable(blockAt(p));
    }

    public static boolean isInteractable(Block block) {
        if (block instanceof BlockDoor) return block.getMaterial() != Material.iron;
        return block instanceof BlockChest
                || block instanceof BlockEnderChest
                || block instanceof BlockWorkbench
                || block instanceof BlockFurnace
                || block instanceof BlockAnvil
                || block instanceof BlockEnchantmentTable
                || block instanceof BlockBrewingStand
                || block instanceof BlockTrapDoor
                || block instanceof BlockFenceGate
                || block instanceof BlockButton
                || block instanceof BlockLever
                || block instanceof BlockBed
                || block instanceof BlockHopper
                || block instanceof BlockDispenser
                || block instanceof BlockJukebox
                || block instanceof BlockNote
                || block instanceof BlockCake
                || block instanceof BlockRedstoneDiode
                || block instanceof BlockDaylightDetector
                || block instanceof BlockCommandBlock
                || block instanceof BlockBeacon
                || block instanceof BlockCauldron
                || block instanceof BlockFlowerPot;
    }

    public static boolean isBlockValid(final Block block) {
        return (block.isFullBlock() || block == Blocks.glass || block == Blocks.stained_glass) &&
                !(block instanceof BlockFalling) &&
                !(block instanceof BlockContainer) &&
                !blacklist.contains(block) &&
                block != Blocks.sand &&
                block != Blocks.gravel &&
                block != Blocks.dispenser &&
                block != Blocks.command_block &&
                block != Blocks.noteblock &&
                block != Blocks.furnace &&
                block != Blocks.crafting_table &&
                block != Blocks.dropper &&
                block != Blocks.pumpkin &&
                block != Blocks.lit_pumpkin &&
                block != Blocks.beacon;
    }
}
