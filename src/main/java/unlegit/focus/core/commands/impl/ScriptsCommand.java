package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.components.ComponentHandler;
import unlegit.focus.components.impl.ScriptComponent;

public class ScriptsCommand extends Command {

    public ScriptsCommand() {
        // wtf are descriptions even for
        // OHH shxzu skidded modules like the lazy bum he is
        // wow

        // hi hi, no I didn't it's for .help :>
        super("scripts", "reload scripts from el folder", "script");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("reload")) {
            Focus.Logger.chatLog("Usge: .scripts reload");
            return;
        }

        ScriptComponent component = ComponentHandler.getScriptComponent();

        if (component == null) {
            Focus.Logger.chatLog("Wait");
            return;
        }

        component.getHandoff().reload();
        Focus.Logger.chatLog("Reloaded scripts");
    }
}
