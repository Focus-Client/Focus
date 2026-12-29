package unlegit.focus.scripting.api;

import net.minecraft.client.Minecraft;
import org.angelscript.ScriptCallback;
import unlegit.focus.Focus;
import unlegit.focus.utilities.impl.client.GameTimerUtils;
import unlegit.focus.utilities.impl.misc.Date;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class ClientApi extends ApiSource {

    @Override
    public String namespace() {
        return "client";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("string name()", g -> g.setReturnString(Focus.NAME));
        fn.accept("string date()", g -> g.setReturnString(Date.getDate()));
        fn.accept("string version()", g -> g.setReturnString(Focus.VERSION));
        fn.accept("string build()", g -> g.setReturnString(Focus.BUILD));
        fn.accept("int64 time()", g -> g.setReturnQWord(System.currentTimeMillis())); //sybau krylaic
        fn.accept("int fps()", g -> g.setReturnDWord(Minecraft.getDebugFPS()));
        fn.accept("void timer(float)", g -> GameTimerUtils.set(g.getArgFloat(0)));
        fn.accept("void resetTimer()", g -> GameTimerUtils.reset());
        fn.accept("float timerSpeed()", g -> g.setReturnFloat(GameTimerUtils.getSpeed()));
    }
}
