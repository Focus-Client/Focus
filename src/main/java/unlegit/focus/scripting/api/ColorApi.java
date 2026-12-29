package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.client.ColorUtils;

import java.awt.Color;
import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class ColorApi extends ApiSource {

    @Override
    public String namespace() {
        return "color";
    }

    private static Color c(int argb) {
        return new Color(argb, true);
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("int main()", g -> g.setReturnDWord(ColorUtils.getMainColor().getRGB()));
        fn.accept("int theme()", g -> g.setReturnDWord(ColorUtils.getColor().getRGB()));
        fn.accept("int themeSecond()", g -> g.setReturnDWord(ColorUtils.getColors().getSecond().getRGB()));
        fn.accept("int gradientStart()", g -> g.setReturnDWord(ColorUtils.getGradientStart().getRGB()));
        fn.accept("int gradientEnd()", g -> g.setReturnDWord(ColorUtils.getGradientEnd().getRGB()));
        fn.accept("int wave(int)", g -> g.setReturnDWord(ColorUtils.getWaveColor(g.getArgDWord(0))));
        fn.accept("int astolfo(int, int)", g -> g.setReturnDWord(ColorUtils.astolfoColors(g.getArgDWord(0), g.getArgDWord(1)).getRGB()));
        fn.accept("int withAlpha(int, int)", g -> g.setReturnDWord(ColorUtils.withAlpha(c(g.getArgDWord(0)), g.getArgDWord(1))));
        fn.accept("int opacity(int, float)", g -> g.setReturnDWord(ColorUtils.applyOpacity(g.getArgDWord(0), g.getArgFloat(1))));
        fn.accept("int mix(int, int, float)", g -> g.setReturnDWord(ColorUtils.interpolateColor(g.getArgDWord(0), g.getArgDWord(1), g.getArgFloat(2))));
        fn.accept("int mixHue(int, int, float)",
                g -> g.setReturnDWord(ColorUtils.interpolateColorHue(c(g.getArgDWord(0)), c(g.getArgDWord(1)), g.getArgFloat(2)).getRGB()));
        fn.accept("int backAndForth(int, int, int, int, bool)",
                g -> g.setReturnDWord(ColorUtils.interpolateColorsBackAndForth(g.getArgDWord(0), g.getArgDWord(1),
                        c(g.getArgDWord(2)), c(g.getArgDWord(3)), boolArg(g, 4)).getRGB()));
    }
}
