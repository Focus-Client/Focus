package unlegit.focus.scripting;

import org.angelscript.AngelScriptEngine;
import org.angelscript.ContextState;
import org.angelscript.ScriptContext;
import org.angelscript.ScriptFunction;
import org.angelscript.TypeInfo;
import unlegit.focus.Focus;
import unlegit.focus.core.events.interfaces.Event;
import unlegit.focus.utilities.intefaces.IMinecraft;

import java.util.ArrayDeque;

public class ScriptCycle implements IMinecraft {
    private static final ArrayDeque<ScriptContext> FREE = new ArrayDeque<>();
    private static final int MAX_DEPTH = 16;
    private static final Object LOCK = new Object();
    private static int depth;

    ScriptedModule script;
    AngelScriptEngine engine;
    long object; // script's module
    TypeInfo type;

    ScriptFunction onEnable;
    ScriptFunction onDisable;
    final java.util.Map<Class<? extends Event>, ScriptFunction> handlers = new java.util.LinkedHashMap<>();

    public ScriptCycle(ScriptedModule module, AngelScriptEngine engine, long object, TypeInfo type) {
        this.script = module;
        this.engine = engine;
        this.object = object;
        this.type = type;

        onEnable = type.getMethodByDecl("void onEnable()");
        onDisable = type.getMethodByDecl("void onDisable()");

        for (ScriptEvents.Entry entry : ScriptEvents.ALL) {
            ScriptFunction handler = type.getMethodByDecl(entry.declaration());

            if (handler != null) {
                handlers.put(entry.type(), handler);
            }
        }
    }

    void call(ScriptFunction function, Event event) {
        synchronized (LOCK) {
            Event previous = ScriptEvents.current;
            ScriptEvents.current = event;

            try {
                call(function);
            } finally {
                ScriptEvents.current = previous;
            }
        }
    }

    void call(ScriptFunction function) {
        if (function == null) {
            return;
        }

        String error;

        synchronized (LOCK) {
            error = run(function);
        }
        if (error != null) {
            log(script.getLabel() + ": " + error);
            script.setEnabled(false);
        }
    }
    private String run(ScriptFunction function) {
        if (depth >= MAX_DEPTH) {
            return function.getName() + " keeps triggering itself";
        }

        ScriptContext context = FREE.isEmpty() ? engine.createContext() : FREE.pop();
        depth++;

        try {
            if (context.prepare(function) < 0) {
                return "could not run " + function.getName();
            }

            context.setObject(object);
            context.execute();

            if (context.getState() == ContextState.EXECUTION_EXCEPTION) {
                return context.getExceptionString() + " (line " + context.getExceptionLineNumber() + ")";
            }

            return null;
        } finally {
            context.unprepare();
            FREE.push(context);
            depth--;
        }
    }

    // chatLog needs player
    private static void log(String text) {
        if (mc.thePlayer == null) {
            Focus.Logger.systemLog(text);
        } else {
            Focus.Logger.chatLog(text);
        }
    }
}
