package unlegit.focus.core.config;

import com.google.gson.JsonObject;
import unlegit.focus.Focus;
import unlegit.focus.modules.Module;

import java.util.LinkedHashMap;
import java.util.Map;

public class BindsConfig extends Config {

    private final Map<String, Integer> configBinds = new LinkedHashMap<>();

    public BindsConfig() {
        super("binds", ConfigPaths.root());
    }

    public Map<String, Integer> getConfigBinds() {
        return configBinds;
    }

    public void bindConfig(String name, int key) {
        configBinds.keySet().removeIf(existing -> configBinds.get(existing) == key);
        configBinds.put(name, key);
    }

    public void unbindConfig(int key) {
        configBinds.keySet().removeIf(existing -> configBinds.get(existing) == key);
    }

    @Override
    public JsonObject save() {
        JsonObject object = new JsonObject();
        JsonObject modulesObject = new JsonObject();

        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            modulesObject.addProperty(module.getLabel(), module.getKey());
        }

        object.add("Modules", modulesObject);

        JsonObject configsObject = new JsonObject();

        for (Map.Entry<String, Integer> entry : configBinds.entrySet()) {
            configsObject.addProperty(entry.getKey(), entry.getValue());
        }

        object.add("Configs", configsObject);
        return object;
    }

    @Override
    public void load(JsonObject object) {
        configBinds.clear();

        if (object.has("Configs")) {
            JsonObject configsObject = object.getAsJsonObject("Configs");

            for (Map.Entry<String, com.google.gson.JsonElement> entry : configsObject.entrySet()) {
                configBinds.put(entry.getKey(), entry.getValue().getAsInt());
            }
        }

        if (!object.has("Modules")) {
            return;
        }

        JsonObject modulesObject = object.getAsJsonObject("Modules");

        for (Module module : Focus.INSTANCE.getModuleManager().getModules()) {
            if (modulesObject.has(module.getLabel())) {
                module.setKey(modulesObject.get(module.getLabel()).getAsInt());
            }
        }
    }
}