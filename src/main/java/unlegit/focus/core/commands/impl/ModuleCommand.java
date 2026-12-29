package unlegit.focus.core.commands.impl;

import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.core.settings.Setting;
import unlegit.focus.core.settings.impl.*;
import unlegit.focus.modules.Module;
import unlegit.focus.utilities.impl.client.KeyUtils;

public class ModuleCommand extends Command {

    public ModuleCommand() {
        super("module", "Manage settings with commands.", "m");
    }

    @Override
    public void execute(String[] args) {
        if (args.length < 3) {
            Focus.Logger.chatLog("Usage: .module <module> <setting> <value>");
            return;
        }

        String moduleName = args[0];
        String settingName = args[1];
        String value = args[2];

        Module module = Focus.INSTANCE.getModuleManager().getModule(moduleName);

        if (module == null) {
            Focus.Logger.chatLog("Module not found: " + moduleName);
            return;
        }

        Setting<?> target = Setting.byLabel(module, settingName);

        if (target == null) {
            Focus.Logger.chatLog("Setting not found: " + settingName);
            return;
        }

        try {
            if (!apply(target, value)) {
                Focus.Logger.chatLog("Unsupported setting type.");
                return;
            }
        } catch (Exception e) {
            Focus.Logger.chatLog("Invalid value for setting.");
            return;
        }

        Focus.Logger.chatLog("Set " + module.getLabel() + " " + settingName + " to " + value);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean apply(Setting<?> target, String value) {
        if (target instanceof BoolSetting) {
            ((BoolSetting) target).setValue(Boolean.parseBoolean(value));
            return true;
        }

        if (target instanceof NumberSetting) {
            ((NumberSetting) target).setValue(Double.parseDouble(value));
            return true;
        }

        if (target instanceof StringSetting) {
            ((StringSetting) target).setValue(value);
            return true;
        }

        if (target instanceof ColorSetting) {
            ((ColorSetting) target).setValue((int) Long.parseLong(value.replace("#", ""), 16));
            return true;
        }

        if (target instanceof BindSetting) {
            ((BindSetting) target).bind(KeyUtils.stringToKey(value));
            return true;
        }

        if (target instanceof ModeSetting<?> mode) {
            if (mode.setByName(value)) {
                return true;
            }

            Focus.Logger.chatLog("Invalid mode");

            for (String name : mode.getNames()) {
                Focus.Logger.chatLog(" - " + name);
            }

            return false;
        }

        if (target instanceof MultiModeSetting) {
            MultiModeSetting multi = (MultiModeSetting) target;

            for (Object constant : multi.getValues()) {
                if (((Enum<?>) constant).name().equalsIgnoreCase(value)) {
                    multi.toggle((Enum) constant);
                    return true;
                }
            }

            Focus.Logger.chatLog("Invalid mode");

            for (Object constant : multi.getValues()) {
                Focus.Logger.chatLog(" - " + ((Enum<?>) constant).name());
            }

            return false;
        }

        return false;
    }

    public static String normalize(String input) {
        return input == null ? "" : input.replace(" ", "")
                .replace("_", "")
                .toLowerCase();
    }
}