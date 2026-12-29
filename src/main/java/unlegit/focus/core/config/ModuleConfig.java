package unlegit.focus.core.config;

import com.google.gson.JsonObject;
import unlegit.focus.Focus;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

import java.io.File;

public class ModuleConfig extends Config {

    public ModuleConfig(String name) {
        super(name, ConfigPaths.modules());
    }

    @Override
    public JsonObject save() {
        JsonObject object = new JsonObject();
        JsonObject modulesObject = new JsonObject();

        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            if (module.getCategory() == ModuleCategory.VISUAL) {
                continue;
            }

            modulesObject.add(module.getLabel(), module.save());
        }

        object.add("Modules", modulesObject);
        return object;
    }

    @Override
    public void load(JsonObject object) {
        if (!object.has("Modules")) {
            return;
        }

        JsonObject modulesObject = object.getAsJsonObject("Modules");

        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            if (module.getCategory() == ModuleCategory.VISUAL) {
                continue;
            }

            if (modulesObject.has(module.getLabel())) {
                module.load(ConfigValues.readObject(modulesObject.get(module.getLabel())));
            }
        }
    }

    public static ModuleConfig defaultConfig() {
        return new ModuleConfig(ConfigPaths.DEFAULT_PROFILE);
    }

    public File getDirectory() {
        return ConfigPaths.modules();
    }
}