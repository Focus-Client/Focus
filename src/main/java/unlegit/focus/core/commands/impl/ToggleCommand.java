package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.modules.Module;

public class ToggleCommand extends Command {
    public ToggleCommand() {
        super("toggle",
                "Toggle modules by commands.", "t");
    }

    @Override
    public void execute(String[] args) {

        if (args.length != 1) {
            Focus.Logger.chatLog("Usage: .toggle <module>");
            return;
        }

        final String moduleName = args[0];
        final Module module = Focus.INSTANCE.getModuleManager().getModule(moduleName);

        if (module != null) {
            module.toggle();
            Focus.Logger.chatLog("Toggled " + module.getLabel() + "!");
        } else {
            Focus.Logger.chatLog("Cannot find module \"" + moduleName + "\"");
        }
    }
}
