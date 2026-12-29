package net.minecraft.client.audio;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

public class DynamicMusicSounds
{
    public static void ensureRegistered(Minecraft mcIn, ResourceLocation location)
    {
        ensureRegistered(mcIn, location, SoundCategory.MUSIC, true);
    }

    public static void ensureRegistered(Minecraft mcIn, ResourceLocation location, SoundCategory category, boolean streaming)
    {
        if (mcIn.getSoundHandler().getSound(location) != null)
        {
            return;
        }

        SoundEventAccessorComposite composite = new SoundEventAccessorComposite(location, 1.0D, 1.0D, category);
        composite.addSoundToEventPool(new SoundEventAccessor(new SoundPoolEntry(location, 1.0D, 1.0D, streaming), 1));
        mcIn.getSoundHandler().registerSound(composite);
    }
}
