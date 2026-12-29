package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.components.impl.CommandComponent;

public class HelpCommand extends Command {
    public HelpCommand() {
        super("help", "help meeee", "h");
    }

    @Override
    public void execute(String[] args) {
        for (Command command : CommandComponent.INSTANCE.getCommands().values()) {
            Focus.Logger.chatLog(command.getName() + " - " + command.getDescription() + " ["+command.getAlias()+"]");
        }
    }
}
