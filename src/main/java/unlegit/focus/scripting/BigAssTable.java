package unlegit.focus.scripting;

import org.angelscript.AngelScriptEngine;
import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import unlegit.focus.Focus;
import unlegit.focus.scripting.api.AnimationApi;
import unlegit.focus.scripting.api.ApiSource;
import unlegit.focus.scripting.api.ChatApi;
import unlegit.focus.scripting.api.ClipboardApi;
import unlegit.focus.scripting.api.ColorApi;
import unlegit.focus.scripting.api.EventApi;
import unlegit.focus.scripting.api.FriendsApi;
import unlegit.focus.scripting.api.GlApi;
import unlegit.focus.scripting.api.InternalApi;
import unlegit.focus.scripting.api.InventoryApi;
import unlegit.focus.scripting.api.KeysApi;
import unlegit.focus.scripting.api.MathApi;
import unlegit.focus.scripting.api.MoveApi;
import unlegit.focus.scripting.api.PacketsApi;
import unlegit.focus.scripting.api.RenderApi;
import unlegit.focus.scripting.api.RotationApi;
import unlegit.focus.scripting.api.SoundApi;
import unlegit.focus.scripting.api.WorldApi;
import unlegit.focus.scripting.api.ClientApi;
import unlegit.focus.scripting.api.ModulesApi;
import unlegit.focus.scripting.api.PlayerApi;

import java.util.List;

// Will he perform when he has money right in front of him?
// not a big ass table anymore :sob:
public class BigAssTable {

    public static final class Callback implements ScriptCallback {
        private final ScriptCallback delegate;

        public Callback(ScriptCallback delegate) {
            this.delegate = delegate;
        }

        @Override
        public void invoke(ScriptGeneric generic) {
            delegate.invoke(generic);
        }
    }

    private final List<ApiSource> sources = List.of(
            new ClientApi(),
            new ChatApi(),
            new PlayerApi(),
            new ModulesApi(),
            new MoveApi(),
            new MathApi(),
            new ColorApi(),
            new KeysApi(),
            new FriendsApi(),
            new ClipboardApi(),
            new PacketsApi(),
            new InventoryApi(),
            new WorldApi(),
            new RenderApi(),
            new GlApi(),
            new RotationApi(),
            new EventApi(),
            new AnimationApi(),
            new SoundApi(),
            new InternalApi()
    );

    public void register(AngelScriptEngine engine) {
        for (ApiSource source : sources) {
            engine.setDefaultNamespace(source.namespace());

            source.register((declaration, callback) -> {
                int result = engine.registerGlobalFunction(declaration, new Callback(callback));
                if (result < 0) {
                    Focus.Logger.systemLog("Could not register " + source.namespace() + "::" + declaration + " (" + result + ")");
                }
            });
        }

        engine.setDefaultNamespace("");
    }
}
