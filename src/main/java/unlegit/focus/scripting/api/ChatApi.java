package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.NotificationComponent;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class ChatApi extends ApiSource {

    @Override
    public String namespace() {
        return "chat";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void log(const string &in)", g -> Focus.Logger.systemLog("[script] " + g.getArgString(0)));
        fn.accept("void send(const string &in)", g -> player().sendChatMessage(g.getArgString(0)));
        fn.accept("void notify(const string &in)", g -> NotificationComponent.pop(g.getArgString(0)));
        fn.accept("void notify(const string &in, const string &in)", g -> NotificationComponent.pop(g.getArgString(0), g.getArgString(1)));
        fn.accept("void notify(const string &in, int)", g -> NotificationComponent.pop(g.getArgString(0), g.getArgDWord(1)));
        fn.accept("void print(const string &in)", g -> {
            if (mc.thePlayer == null) {
                Focus.Logger.systemLog("[script] " + g.getArgString(0));
            } else {
                Focus.Logger.chatLog(g.getArgString(0));
            }
        });
    }
}
