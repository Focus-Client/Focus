package unlegit.focus.core.commands.impl;

import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.modules.Module;
import unlegit.focus.utilities.impl.client.KeyUtils;

import java.util.ArrayList;
import java.util.List;

public class BindCommand extends Command {
    public BindCommand() {
        super("bind", "Binds a module to a key.", "b");
    }

    @Override
    public void execute(String[] args) {

        if (args.length == 2) {
            Module module = Focus.INSTANCE.getModuleManager().getModule(args[0]);

            String keyName = args[1];

            if (module != null) {
                int keyCode = KeyUtils.stringToKey(keyName);

                module.setKey(keyCode);

                Focus.Logger.chatLog(
                        "Bound " + module.getLabel() + " to " + KeyUtils.getKeyName(keyCode) + "."
                );
            } else {
                Focus.Logger.chatLog("Module \"" + args[0] + "\" was not found.");
            }
            return;
        }

        if (args.length == 1) {

            if (args[0].equalsIgnoreCase("clear")) {

                for (Module m : Focus.INSTANCE.getModuleManager().getModules()) {
                    m.setKey(Keyboard.KEY_NONE);
                }

                Focus.Logger.chatLog("Cleared all binds.");
            }

            else if (args[0].equalsIgnoreCase("list")) {

                List<Module> boundModules = new ArrayList<>();

                for (Module m : Focus.INSTANCE.getModuleManager().getModules()) {
                    if (m.getKey() != Keyboard.KEY_NONE) {
                        boundModules.add(m);
                    }
                }

                if (!boundModules.isEmpty()) {
                    Focus.Logger.chatLog("Current binds:");

                    for (Module module : boundModules) {
                        Focus.Logger.chatLog(
                                module.getLabel() + ": " + KeyUtils.getKeyName(module.getKey())
                        );
                    }
                } else {
                    Focus.Logger.chatLog("No modules are currently bound.");
                }
            }
        }
    }

    public static int stringToKey(String keyName) {
        return KeyUtils.stringToKey(keyName);
    }

}
