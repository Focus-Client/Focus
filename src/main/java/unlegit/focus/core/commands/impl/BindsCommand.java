package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;

public class BindsCommand extends Command {

    public BindsCommand() {
        super("binds", "Save or load key binds.", "bindconfig");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            Focus.Logger.chatLog("Usage: .binds save/load");
            return;
        }

        String action = args[0].toLowerCase();
        if (action.equals("save")) {
            if (Focus.INSTANCE.getBindsConfig().saveToFile()) {
                Focus.Logger.chatLog("Successfully saved key binds!");
            } else {
                Focus.Logger.chatLog("Failed to save key binds.");
            }
        } else if (action.equals("load")) {
            if (Focus.INSTANCE.getBindsConfig().loadFromFile()) {
                Focus.Logger.chatLog("Successfully loaded key binds!");
            } else {
                Focus.Logger.chatLog("Failed to load key binds.");
            }
        } else {
            Focus.Logger.chatLog("Usage: .binds save/load");
        }
    }
}