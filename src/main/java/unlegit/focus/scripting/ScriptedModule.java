package unlegit.focus.scripting;

import unlegit.focus.Focus;
import unlegit.focus.core.events.interfaces.Event;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

import java.io.File;

// Will he perform when he has money right in front of him?
public class ScriptedModule extends Module {
    File scriptFile;
    ScriptCycle moduleCycle;

    public ScriptedModule(File scriptFile, String name, String description, ModuleCategory category) {
        super(name, description, category);
        this.scriptFile = scriptFile;
    }

    @Override
    public void onEnable() {
        moduleCycle.call(moduleCycle.onEnable);

        if (!isEnabled()) {
            return;
        }

        for (var handler : moduleCycle.handlers.entrySet()) {
            subscribe(handler.getKey(), handler.getValue());
        }
    }

    private <E extends Event> void subscribe(Class<E> type, org.angelscript.ScriptFunction handler) {
        Focus.INSTANCE.getEventBus().subscribe(this, type, event -> moduleCycle.call(handler, event));
    }

    @Override
    public void onDisable() {
        moduleCycle.call(moduleCycle.onDisable);
    }

    BoolSetting addScriptBool(String label, boolean value) {
        return addSetting(new BoolSetting(label, value));
    }

    NumberSetting addScriptNumber(String label, double value, double min, double max, double step) {
        return addSetting(new NumberSetting(label, value, min, max, step));
    }

    ModeSetting<String> addScriptMode(String label, String value, String... modes) {
        return addSetting(ModeSetting.text(label, value, modes));
    }

    // Visual, visual or VISUAL
    public static ModuleCategory category(String text) {
        for (ModuleCategory category : ModuleCategory.values()) {
            if (category.name().equalsIgnoreCase(text) || category.getName().equalsIgnoreCase(text)) {
                return category;
            }
        }

        return null;
    }
}
