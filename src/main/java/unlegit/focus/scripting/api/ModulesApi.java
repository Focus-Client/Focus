package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.Focus;
import unlegit.focus.modules.Module;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class ModulesApi extends ApiSource {

    @Override
    public String namespace() {
        return "modules";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("bool enabled(const string &in)", g -> bool(g, module(g.getArgString(0)).isEnabled()));
        fn.accept("void toggle(const string &in)", g -> module(g.getArgString(0)).toggle());
        fn.accept("void setEnabled(const string &in, bool)", g -> module(g.getArgString(0)).setEnabled(boolArg(g, 1)));
    }

    private static Module module(String name) {
        Module module = Focus.INSTANCE.getModuleManager().getModule(name);

        if (module == null) {
            throw new IllegalArgumentException("no module called '" + name + "'");
        }

        return module;
    }
}
