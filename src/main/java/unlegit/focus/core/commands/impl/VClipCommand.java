package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public class VClipCommand extends Command {
    public VClipCommand() {
        super("vclip", "Makes you vertically clip through a certain amount of blocks.", "v");
    }

    @Override
    public void execute(String[] args) {
        if (args.length != 1) {
            Focus.Logger.chatLog("Usage: .vclip blocks");
            return;
        }

        mc.thePlayer.setPosition(mc.thePlayer.posX, mc.thePlayer.posY + Double.parseDouble(args[0]), mc.thePlayer.posZ);
        Focus.Logger.chatLog("Successfully vertically clipped " + Double.parseDouble(args[0]) + " blocks");
    }
}
