package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.utilities.impl.client.KeyUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class KeysApi extends ApiSource {

    @Override
    public String namespace() {
        return "keys";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("bool down(int)", g -> bool(g, Keyboard.isKeyDown(g.getArgDWord(0))));
        fn.accept("string name(int)", g -> g.setReturnString(KeyUtils.getKeyName(g.getArgDWord(0))));
        fn.accept("int code(const string &in)", g -> g.setReturnDWord(KeyUtils.stringToKey(g.getArgString(0))));
        fn.accept("bool isMouse(int)", g -> bool(g, KeyUtils.isMouseKey(g.getArgDWord(0))));
        fn.accept("bool isModifier(int)", g -> bool(g, KeyUtils.isModifier(g.getArgDWord(0))));
    }
}
