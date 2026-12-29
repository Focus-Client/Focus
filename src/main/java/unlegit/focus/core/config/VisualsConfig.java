package unlegit.focus.core.config;

import com.google.gson.JsonObject;
import unlegit.focus.Focus;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.visual.hud.DraggableHudElement;

public class VisualsConfig extends Config {

    public VisualsConfig(String name) {
        super(name, ConfigPaths.visuals());
    }

    @Override
    public JsonObject save() {
        JsonObject object = new JsonObject();
        JsonObject modulesObject = new JsonObject();

        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            if (module.getCategory() == ModuleCategory.VISUAL) {
                modulesObject.add(module.getLabel(), module.save());
            }
        }

        object.add("Modules", modulesObject);

        object.add("Draggables", DraggableHudElement.saveAll());
        return object;
    }

    @Override
    public void load(JsonObject object) {
        if (!object.has("Modules") && !object.has("Draggables")) {
            return;
        }

        JsonObject modulesObject = object.has("Modules")
                ? object.getAsJsonObject("Modules") : new JsonObject();

        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            if (module.getCategory() != ModuleCategory.VISUAL) {
                continue;
            }

            if (modulesObject.has(module.getLabel())) {
                module.load(ConfigValues.readObject(modulesObject.get(module.getLabel())));
            }
        }

        JsonObject draggablesObject = object.has("Draggables") && object.get("Draggables").isJsonObject()
                ? object.getAsJsonObject("Draggables") : new JsonObject();

        DraggableHudElement.loadAll(draggablesObject);
    }

    public static VisualsConfig defaultConfig() {
        return new VisualsConfig(ConfigPaths.DEFAULT_PROFILE);
    }
}
