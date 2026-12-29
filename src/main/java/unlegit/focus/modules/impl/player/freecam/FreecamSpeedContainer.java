package unlegit.focus.modules.impl.player.freecam;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

public class FreecamSpeedContainer extends Container {

    public static final int SLOTS = 9;

    private final ItemStack[] stacks = new ItemStack[SLOTS];

    public FreecamSpeedContainer() {
        for (int i = 0; i < SLOTS; ++i) {
            ItemStack stack = new ItemStack(Items.sugar);
            stack.setStackDisplayName(EnumChatFormatting.AQUA + "Speed " + (i + 1));
            this.stacks[i] = stack;
            this.addSlotToContainer(new FreecamSpeedSlot(stack, i, 8 + i * 20, 24));
        }
    }

    @Override
    public boolean canInteractWith(EntityPlayer playerIn) {
        return true;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
        return null;
    }

    @Override
    public ItemStack slotClick(int slotId, int clickedButton, int mode, EntityPlayer playerIn) {
        return null;
    }

    @Override
    public void onContainerClosed(EntityPlayer playerIn) {
    }

    private static final class FreecamSpeedSlot extends Slot {

        private final ItemStack stack;

        private FreecamSpeedSlot(ItemStack stack, int index, int x, int y) {
            super(null, index, x, y);
            this.stack = stack;
        }

        @Override
        public ItemStack getStack() {
            return this.stack;
        }

        @Override
        public boolean getHasStack() {
            return true;
        }

        @Override
        public void putStack(ItemStack stackIn) {
        }

        @Override
        public void onSlotChanged() {
        }

        @Override
        public int getSlotStackLimit() {
            return 1;
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return false;
        }

        @Override
        public boolean canTakeStack(EntityPlayer playerIn) {
            return false;
        }

        @Override
        public ItemStack decrStackSize(int amount) {
            return this.stack;
        }
    }
}
