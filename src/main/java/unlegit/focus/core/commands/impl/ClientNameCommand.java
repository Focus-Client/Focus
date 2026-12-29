package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.modules.impl.visual.HudModule;

public class ClientNameCommand extends Command {

    public ClientNameCommand() {
        super("clientname", "Changes the client name in watermarks", "cname");
    }

    @Override
    public void execute(String[] args) {
        if (args.length < 1) {
            Focus.Logger.chatLog("Usage: .clientname <name>");
            return;
        }

        String newName = String.join(" ", args);

        HudModule.name().setValue(newName);
        Focus.Logger.chatLog("Set client name to: " + newName);
    }
}