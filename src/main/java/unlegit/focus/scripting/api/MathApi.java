package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.math.MathUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class MathApi extends ApiSource {

    @Override
    public String namespace() {
        return "math";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("double random(double, double)", g -> g.setReturnDouble(MathUtils.getRandom(g.getArgDouble(0), g.getArgDouble(1))));
        fn.accept("int randomInt(int, int)", g -> g.setReturnDWord(MathUtils.getRandomInt(g.getArgDWord(0), g.getArgDWord(1))));
        fn.accept("double round(double, int)", g -> g.setReturnDouble(MathUtils.round(g.getArgDouble(0), g.getArgDWord(1))));
        fn.accept("double clamp(double, double, double)",
                g -> g.setReturnDouble(MathUtils.clamp(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2))));
        fn.accept("float wrapDegrees(float)", g -> g.setReturnFloat(MathUtils.wrapDegrees(g.getArgFloat(0))));
        fn.accept("float angleDiff(float, float)", g -> g.setReturnFloat(MathUtils.getAngleDifference(g.getArgFloat(0), g.getArgFloat(1))));
        fn.accept("double wrappedDiff(double, double)", g -> g.setReturnDouble(MathUtils.wrappedDifference(g.getArgDouble(0), g.getArgDouble(1))));
        fn.accept("double interpolate(double, double)", g -> g.setReturnDouble(MathUtils.interpolate(g.getArgDouble(0), g.getArgDouble(1))));
    }
}
