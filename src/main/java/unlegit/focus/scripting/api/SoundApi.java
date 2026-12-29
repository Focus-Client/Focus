package unlegit.focus.scripting.api;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import org.angelscript.ScriptCallback;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class SoundApi extends ApiSource {

    @Override
    public String namespace() {
        return "sound";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void play(const string &in)", g ->
                mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation(g.getArgString(0)), 1.0f)));
        fn.accept("void play(const string &in, float)", g ->
                mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation(g.getArgString(0)), g.getArgFloat(1))));
        fn.accept("void playAt(const string &in, float, float)", g ->
                player().playSound(g.getArgString(0), g.getArgFloat(1), g.getArgFloat(2)));
    }
}
