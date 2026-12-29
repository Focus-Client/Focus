package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.modules.Module;

public class HideCommand extends Command {

    public HideCommand() {
        super("hide", "Hides a module", "h");
    }

    @Override
    public void execute(String[] args) {
        if (args.length != 1) {
            Focus.Logger.chatLog("Usage: .hide <module>");
            return;
        }

        final String moduleName = args[0];
        final Module module = Focus.INSTANCE.getModuleManager().getModule(moduleName);
        if (module != null) {
            module.setHidden(!module.isHidden());
            if (module.isHidden()) {
                Focus.Logger.chatLog("Hid " + module.getLabel() + "!");
            } else {
                Focus.Logger.chatLog("Unhid " + module.getLabel() + "!");
            }
        } else {
            Focus.Logger.chatLog("Cannot find module \"" + moduleName + "\"");
        }
    }
}
