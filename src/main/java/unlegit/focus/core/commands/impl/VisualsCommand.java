package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.core.config.ConfigPaths;
import unlegit.focus.core.config.VisualsConfig;
import unlegit.focus.utilities.impl.client.FolderUtils;

import java.io.File;
import java.util.List;

public class VisualsCommand extends Command {

    public VisualsCommand() {
        super("visuals", "Save, load or open the folder of visual module and HUD profiles.", "visualconfig");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            Focus.Logger.chatLog("Usage: .visuals save/load/delete/list/folder <name>");
            return;
        }

        String action = args[0].toLowerCase();
        String name = args.length > 1 ? join(args, 1) : ConfigPaths.DEFAULT_PROFILE;

        switch (action) {
            case "save":
                Focus.Logger.chatLog(new VisualsConfig(name).saveToFile()
                        ? "Successfully saved visuals profile " + name + "!"
                        : "Failed to save visuals profile " + name + ".");
                break;

            case "load":
                Focus.Logger.chatLog(new VisualsConfig(name).loadFromFile()
                        ? "Successfully loaded visuals profile " + name + "!"
                        : "Failed to load visuals profile " + name + ".");
                break;

            case "delete": {
                if (name.equalsIgnoreCase(ConfigPaths.DEFAULT_PROFILE)) {
                    Focus.Logger.chatLog(
                            "You cannot delete the autosaved " + ConfigPaths.DEFAULT_PROFILE + " profile.");
                    break;
                }

                Focus.Logger.chatLog(ConfigPaths.delete(ConfigPaths.visuals(), name)
                        ? "Successfully deleted visuals profile " + name + "."
                        : "The visuals profile " + name + " does not exist.");
                break;
            }

            case "list":
                listProfiles();
                break;

            case "folder":
                openFolder();
                break;

            default:
                Focus.Logger.chatLog("Usage: .visuals save/load/delete/list/folder <name>");
        }
    }

    private void listProfiles() {
        List<String> names = ConfigPaths.visualsProfiles();

        if (names.isEmpty()) {
            Focus.Logger.chatLog("No visuals profiles found.");
            return;
        }

        for (String name : names) {
            Focus.Logger.chatLog(name);
        }
    }

    private void openFolder() {
        File directory = ConfigPaths.visuals();

        Focus.Logger.chatLog("Visuals folder: " + directory.getAbsolutePath());

        if (!FolderUtils.openFolder(directory)) {
            Focus.Logger.chatLog("Could not open the folder automatically.");
        }
    }

    static String join(String[] args, int from) {
        StringBuilder builder = new StringBuilder();

        for (int i = from; i < args.length; i++) {
            if (builder.length() > 0) {
                builder.append(' ');
            }

            builder.append(args[i]);
        }

        return builder.toString();
    }
}