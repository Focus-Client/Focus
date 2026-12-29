package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.scripting.Scripts;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class SettingsApi extends ApiSource {

    private final Scripts scripts;

    public SettingsApi(Scripts scripts) {
        this.scripts = scripts;
    }

    @Override
    public String namespace() {
        return "settings";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("int addBool(const string &in, bool)",
                g -> g.setReturnDWord(scripts.addBoolSetting(g.getArgString(0), boolArg(g, 1))));

        fn.accept("int addNumber(const string &in, double, double, double, double)",
                g -> g.setReturnDWord(scripts.addNumberSetting(g.getArgString(0),
                        g.getArgDouble(1), g.getArgDouble(2), g.getArgDouble(3), g.getArgDouble(4))));

        // modes are comma separated options list then default
        fn.accept("int addMode(const string &in, const string &in, const string &in)",
                g -> g.setReturnDWord(scripts.addModeSetting(g.getArgString(0), g.getArgString(2),
                        g.getArgString(1).split(","))));

        fn.accept("bool getBool(int)",
                g -> bool(g, ((BoolSetting) scripts.scriptSetting(g.getArgDWord(0))).getValue()));

        fn.accept("double getNumber(int)",
                g -> g.setReturnDouble(((NumberSetting) scripts.scriptSetting(g.getArgDWord(0))).getValue()));

        fn.accept("string getMode(int)",
                g -> g.setReturnString(((ModeSetting<?>) scripts.scriptSetting(g.getArgDWord(0))).getValue().toString()));
    }
}
