package unlegit.focus.core.commands.impl;


import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.utilities.impl.player.FriendUtils;

public class FriendCommand extends Command {
    public FriendCommand() {
        super("friend", "Manage your client friends", "f");
    }

    @Override
    public void execute(String[] args) {
        if (args.length < 1) {
            Focus.Logger.chatLog("Usage: .friend <add/remove/list/clear>");
            return;
        }

        String action = args[0].toLowerCase();

        switch (action) {
            case "add": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .friend add <username>");
                    return;
                }

                String name = args[1];
                FriendUtils.add(name);
                Focus.Logger.chatLog(name + " is now your friend!");
                break;
            }

            case "remove": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .friend remove <username>");
                    return;
                }

                String name = args[1];
                FriendUtils.remove(name);
                Focus.Logger.chatLog(name + " was removed from friends.");
                break;
            }

            case "list": {
                if (FriendUtils.getFriends().isEmpty()) {
                    Focus.Logger.chatLog("You have no friends");
                    return;
                }

                Focus.Logger.chatLog("Friends: ");
                for (String friend : FriendUtils.getFriends()) {
                    Focus.Logger.chatLog(" - " + friend);
                }
                break;
            }

            case "clear": {
                FriendUtils.clear();
                Focus.Logger.chatLog("Cleared all friends");
                break;
            }

            default: {
                Focus.Logger.chatLog("Usage: .friend add <username>");
                break;
            }
        }
    }
}