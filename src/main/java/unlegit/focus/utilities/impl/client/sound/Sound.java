package unlegit.focus.utilities.impl.client.sound;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.utilities.intefaces.IMinecraft;

@RequiredArgsConstructor
@Getter
public class Sound implements IMinecraft {
    private final ResourceLocation resourceLocation;
    private PositionedSoundRecord sound;

    public void play() {
        if (sound == null)
            sound = PositionedSoundRecord.create(resourceLocation);

        if (mc.getSoundHandler().isSoundPlaying(sound))
            mc.getSoundHandler().stopSound(sound);

        mc.getSoundHandler().playSound(sound);
    }

    public void stop() {
        if (sound == null)
            sound = PositionedSoundRecord.create(resourceLocation);

        if (mc.getSoundHandler().isSoundPlaying(sound))
            mc.getSoundHandler().stopSound(sound);
    }
}
