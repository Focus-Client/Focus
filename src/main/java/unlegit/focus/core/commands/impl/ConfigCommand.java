package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.core.config.ConfigPaths;
import unlegit.focus.core.config.ModuleConfig;
import unlegit.focus.utilities.impl.client.FolderUtils;
import unlegit.focus.utilities.impl.client.KeyUtils;

import java.io.File;
import java.util.List;

public class ConfigCommand extends Command {

    public ConfigCommand() {
        super("config", "Manage your client configs, binds, and visuals.", "c");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            usage();
            return;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "save": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .config save <config name>");
                    return;
                }

                String name = VisualsCommand.join(args, 1);
                new ModuleConfig(name).saveToFile();

                Focus.Logger.chatLog("Successfully saved config " + name + "!");
                break;
            }

            case "load": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .config load <config name>");
                    return;
                }

                String name = VisualsCommand.join(args, 1);

                if (new ModuleConfig(name).loadFromFile()) {
                    Focus.Logger.chatLog("Successfully loaded config " + name + "!");
                } else {
                    Focus.Logger.chatLog("Failed to load config " + name + ".");
                }

                break;
            }

            case "bind": {
                if (args.length < 3) {
                    Focus.Logger.chatLog("Usage: .config bind <config name> <key>");
                    return;
                }

                String keyName = args[args.length - 1];
                String name = VisualsCommand.join(args, 1).substring(0, VisualsCommand.join(args, 1).length() - keyName.length()).trim();
                int keyCode = KeyUtils.stringToKey(keyName);

                Focus.INSTANCE.getBindsConfig().bindConfig(name, keyCode);
                Focus.Logger.chatLog("Bound config " + name + " to " + KeyUtils.getKeyName(keyCode) + ".");
                break;
            }

            case "unbind": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .config unbind <key>");
                    return;
                }

                int keyCode = KeyUtils.stringToKey(args[1]);
                Focus.INSTANCE.getBindsConfig().unbindConfig(keyCode);
                Focus.Logger.chatLog("Unbound config from " + KeyUtils.getKeyName(keyCode) + ".");
                break;
            }

            case "list": {
                listConfigs();
                break;
            }

            case "delete": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .config delete <config name>");
                    return;
                }

                String name = VisualsCommand.join(args, 1);

                if (ConfigPaths.delete(ConfigPaths.modules(), name)) {
                    Focus.Logger.chatLog("Successfully deleted config profile " + name + ".");
                } else {
                    Focus.Logger.chatLog("The config " + name + " does not exist.");
                }

                break;
            }

            case "folder": {
                openFolder(ConfigPaths.modules());
                break;
            }

            case "binds": {
                if (args.length < 2) {
                    Focus.Logger.chatLog("Usage: .config binds save/load");
                    return;
                }

                String action = args[1].toLowerCase();

                if (action.equals("save")) {
                    Focus.Logger.chatLog(Focus.INSTANCE.getBindsConfig().saveToFile()
                            ? "Successfully saved binds config!"
                            : "Failed to save binds config.");
                } else if (action.equals("load")) {
                    Focus.Logger.chatLog(Focus.INSTANCE.getBindsConfig().loadFromFile()
                            ? "Successfully loaded binds config!"
                            : "Failed to load binds config.");
                } else {
                    Focus.Logger.chatLog("Usage: .config binds save/load");
                }

                break;
            }

            case "visuals": {
                String[] visualsArgs = new String[Math.max(0, args.length - 1)];
                System.arraycopy(args, 1, visualsArgs, 0, visualsArgs.length);
                new VisualsCommand().execute(visualsArgs);
                break;
            }

            default:
                usage();
        }
    }

    private void usage() {
        Focus.Logger.chatLog("Usage: .config save/load/bind/unbind/list/delete/folder <config name>");
    }

    private void listConfigs() {
        List<String> names = ConfigPaths.moduleProfiles();

        if (names.isEmpty()) {
            Focus.Logger.chatLog("No configs found.");
            return;
        }

        for (String name : names) {
            Focus.Logger.chatLog(name);
        }
    }

    private void openFolder(File directory) {
        Focus.Logger.chatLog("Config folder: " + directory.getAbsolutePath());

        if (!FolderUtils.openFolder(directory)) {
            Focus.Logger.chatLog("Could not open the folder automatically.");
        }
    }
}