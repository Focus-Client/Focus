package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.player.FriendUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class FriendsApi extends ApiSource {

    @Override
    public String namespace() {
        return "friends";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("bool isFriend(const string &in)", g -> bool(g, FriendUtils.isFriend(g.getArgString(0))));
        fn.accept("void add(const string &in)", g -> FriendUtils.add(g.getArgString(0)));
        fn.accept("void remove(const string &in)", g -> FriendUtils.remove(g.getArgString(0)));
    }
}
