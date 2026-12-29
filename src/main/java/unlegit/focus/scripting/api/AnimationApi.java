package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import unlegit.focus.utilities.impl.animation.Animation;
import unlegit.focus.utilities.impl.animation.Easing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class AnimationApi extends ApiSource {

    private static final int LIMIT = 4096; // way too much but who gives a fuck

    private final List<Animation> animations = new ArrayList<>();

    @Override
    public String namespace() {
        return "anim";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("int create(const string &in, int)",
                g -> g.setReturnDWord(create(g.getArgString(0), g.getArgDWord(1), 0)));
        fn.accept("int create(const string &in, int, double)",
                g -> g.setReturnDWord(create(g.getArgString(0), g.getArgDWord(1), g.getArgDouble(2))));
        fn.accept("float get(int, double)", g -> g.setReturnFloat(animation(g).get(g.getArgDouble(1))));
        fn.accept("float toggle(int, bool)", g -> g.setReturnFloat(animation(g).get(boolArg(g, 1))));
        fn.accept("void set(int, double)", g -> animation(g).set(g.getArgDouble(1)));
        fn.accept("bool done(int)", g -> bool(g, animation(g).isDone()));
    }

    private int create(String name, int ms, double start) {
        if (animations.size() >= LIMIT) {
            throw new IllegalStateException("too many anims");
        }

        animations.add(new Animation(easing(name), ms, start));
        return animations.size() - 1;
    }

    private static Easing easing(String name) {
        for (Easing easing : Easing.values()) {
            if (easing.name().equalsIgnoreCase(name)) {
                return easing;
            }
        }

        throw new IllegalArgumentException("no '" + name + "' easing found");
    }

    private Animation animation(ScriptGeneric g) {
        int handle = g.getArgDWord(0);

        if (handle < 0 || handle >= animations.size()) {
            throw new IllegalArgumentException("not an anim");
        }

        return animations.get(handle);
    }
}
