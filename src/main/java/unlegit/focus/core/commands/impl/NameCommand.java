package unlegit.focus.core.commands.impl;

import net.minecraft.client.gui.GuiScreen;
import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public class NameCommand extends Command {
    public NameCommand() {
        super("name",
                "Copies the username to the clipboard", "ign");
    }

    @Override
    public void execute(String[] args) {

        if (args.length != 0) {
            Focus.Logger.chatLog("Usage: .name or .ign");
            return;
        }

        String s = mc.thePlayer.getName();
        GuiScreen.setClipboardString(s);
        Focus.Logger.chatLog("Copied your username to the clipboard: " + s);
    }
}
