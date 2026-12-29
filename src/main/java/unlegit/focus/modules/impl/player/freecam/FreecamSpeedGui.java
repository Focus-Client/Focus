package unlegit.focus.modules.impl.player.freecam;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import unlegit.focus.modules.impl.player.FreecamModule;

import java.io.IOException;

public class FreecamSpeedGui extends GuiContainer {

    public FreecamSpeedGui() {
        super(new FreecamSpeedContainer());
        this.xSize = 196;
        this.ySize = 66;
    }

    @Override
    public void initGui() {
        this.guiLeft = (this.width - this.xSize) / 2;
        this.guiTop = (this.height - this.ySize) / 2;
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int selected = FreecamModule.speedLevel();

        drawRect(this.guiLeft, this.guiTop, this.guiLeft + this.xSize, this.guiTop + this.ySize, 0xF0101010);
        drawRect(this.guiLeft, this.guiTop, this.guiLeft + this.xSize, this.guiTop + 1, 0xFF505050);
        drawRect(this.guiLeft, this.guiTop + this.ySize - 1, this.guiLeft + this.xSize, this.guiTop + this.ySize, 0xFF505050);
        drawRect(this.guiLeft, this.guiTop, this.guiLeft + 1, this.guiTop + this.ySize, 0xFF505050);
        drawRect(this.guiLeft + this.xSize - 1, this.guiTop, this.guiLeft + this.xSize, this.guiTop + this.ySize, 0xFF505050);

        for (int i = 0; i < FreecamSpeedContainer.SLOTS; ++i) {
            Slot slot = this.inventorySlots.getSlot(i);
            int x = this.guiLeft + slot.xDisplayPosition - 1;
            int y = this.guiTop + slot.yDisplayPosition - 1;

            if (i + 1 == selected) {
                drawRect(x - 1, y - 1, x + 19, y + 19, 0xFFFFFFFF);
            }

            drawRect(x, y, x + 18, y + 18, 0xFF8B8B8B);
            drawRect(x + 1, y + 1, x + 17, y + 17, 0xFF373737);
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        this.fontRendererObj.drawString("Freecam Speed", 8, 8, 0xFFFFFFFF);
        this.fontRendererObj.drawString("Current: " + FreecamModule.speedLevel(), 8, 50, 0xFFA0A0A0);
    }

    @Override
    protected void handleMouseClick(Slot slotIn, int slotId, int clickedButton, int clickType) {
        if (slotIn == null || clickedButton != 0 || clickType != 0) {
            return;
        }

        FreecamModule.setSpeed(slotIn.slotNumber + 1);
        this.mc.displayGuiScreen(null);

        if (this.mc.currentScreen == null) {
            this.mc.setIngameFocus();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1 || keyCode == this.mc.gameSettings.keyBindInventory.getKeyCode()) {
            this.mc.displayGuiScreen(null);

            if (this.mc.currentScreen == null) {
                this.mc.setIngameFocus();
            }

            return;
        }

        super.keyTyped(typedChar, keyCode);
    }
}
