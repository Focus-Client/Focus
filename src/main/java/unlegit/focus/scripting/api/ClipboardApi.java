package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.client.ClipboardUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class ClipboardApi extends ApiSource {

    @Override
    public String namespace() {
        return "clipboard";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void copy(const string &in)", g -> ClipboardUtils.copyText(g.getArgString(0)));
        fn.accept("string paste()", g -> g.setReturnString(ClipboardUtils.getText()));
    }
}
