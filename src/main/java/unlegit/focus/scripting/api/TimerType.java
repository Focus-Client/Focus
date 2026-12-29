package unlegit.focus.scripting.api;

import org.angelscript.AngelScriptEngine;
import org.angelscript.Behaviour;
import org.angelscript.ObjTypeFlags;
import org.angelscript.ScriptGeneric;
import unlegit.focus.utilities.impl.client.TimerUtils;

import java.util.HashMap;
import java.util.Map;

// Will he perform when he has money right in front of him?
public final class TimerType {

    private static final Map<Long, TimerUtils> TIMERS = new HashMap<>();
    private static long next = 1L;

    private TimerType() {
    }

    private static TimerUtils timer(ScriptGeneric g) {
        TimerUtils timer = TIMERS.get(g.getObject());

        if (timer == null) {
            throw new IllegalStateException("timer handle is no longer valid");
        }

        return timer;
    }

    public static void register(AngelScriptEngine engine) {
        engine.registerObjectType("Timer", 0, ObjTypeFlags.REF);
        engine.registerObjectBehaviour("Timer", Behaviour.FACTORY, "Timer@ f()", g -> {
            long handle = next++;
            TIMERS.put(handle, new TimerUtils());
            g.setReturnObject(handle);
        });
        engine.registerObjectBehaviour("Timer", Behaviour.ADDREF, "void f()", g -> {
        });
        engine.registerObjectBehaviour("Timer", Behaviour.RELEASE, "void f()", g -> TIMERS.remove(g.getObject()));

        engine.registerObjectMethod("Timer", "bool hasElapsed(double)", g ->
                g.setReturnByte((byte) (timer(g).hasTimeElapsed(g.getArgDouble(0)) ? 1 : 0)));
        engine.registerObjectMethod("Timer", "bool hasElapsed(double, bool)", g ->
                g.setReturnByte((byte) (timer(g).hasTimeElapsed(g.getArgDouble(0), g.getArgByte(1) != 0) ? 1 : 0)));
        engine.registerObjectMethod("Timer", "int64 time()", g -> g.setReturnQWord(timer(g).getTime()));
        engine.registerObjectMethod("Timer", "int64 timeExact()", g -> g.setReturnQWord((long) timer(g).getTimeExact()));
        engine.registerObjectMethod("Timer", "void reset()", g -> timer(g).reset());
        engine.registerObjectMethod("Timer", "void setTime(int64)", g -> timer(g).setTime(g.getArgQWord(0)));
        engine.registerObjectMethod("Timer", "bool stopAfter(int64)", g ->
                g.setReturnByte((byte) (timer(g).stopAfter(g.getArgQWord(0), false) ? 1 : 0)));
        engine.registerObjectMethod("Timer", "bool stopAfter(int64, bool)", g ->
                g.setReturnByte((byte) (timer(g).stopAfter(g.getArgQWord(0), g.getArgByte(1) != 0) ? 1 : 0)));
    }
}
