package unlegit.focus.modules.impl.player;

import net.minecraft.client.audio.DynamicMusicSounds;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.player.state.PlayerDeathEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.sound.Sound;
import unlegit.focus.utilities.impl.hypixel.HypixelDeathMessages;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class KillSoundsModule extends Module {

    private static final String ROOT = "focus/sounds/";
    private static final Sound[] SOUNDS = {
            new Sound(new ResourceLocation(ROOT + "first.ogg")),
            new Sound(new ResourceLocation(ROOT + "double.ogg")),
            new Sound(new ResourceLocation(ROOT + "triple.ogg")),
            new Sound(new ResourceLocation(ROOT + "spree.ogg"))
    };
    private static final Sound[] MOMMY_SOUNDS = {
            new Sound(new ResourceLocation(ROOT + "m1.ogg")),
            new Sound(new ResourceLocation(ROOT + "m2.ogg")),
            new Sound(new ResourceLocation(ROOT + "m3.ogg")),
            new Sound(new ResourceLocation(ROOT + "m4.ogg")),
            new Sound(new ResourceLocation(ROOT + "m5.ogg")),
            new Sound(new ResourceLocation(ROOT + "m6.ogg")),
            new Sound(new ResourceLocation(ROOT + "m7.ogg")),
            new Sound(new ResourceLocation(ROOT + "m8.ogg"))
    };

    public enum Mode {
        HALO("Halo"),
        MOMMY("Mommy");

        private final String string;

        Mode(String string) {
            this.string = string;
        }

        public String toString() {
            return this.string;
        }
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.HALO);

    private int streak;
    private Sound current;

    private final Deque<Sound> mommyBag = new ArrayDeque<>();
    private Sound lastMommy;

    public KillSoundsModule() {
        super("Kill Sounds", "Plays a sound on every kill", ModuleCategory.PLAYER);
    }

    @EventLink
    public void onPlayerKill(PlayerKillEvent event) {
        streak++;
        play(streak);
    }

    @EventLink
    public void onPlayerDeath(PlayerDeathEvent event) {
        streak = 0;
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        streak = 0;
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null) {
            return;
        }

        Packet<?> packet = event.getPacket();

        if (!(packet instanceof S02PacketChat chatPacket) || chatPacket.getType() == 2
                || chatPacket.getChatComponent() == null) {
            return;
        }

        String message = EnumChatFormatting.getTextWithoutFormattingCodes(chatPacket.getChatComponent().getUnformattedText());

        if (message != null && isSelfDeath(message)) {
            streak = 0;
        }
    }

    @Override
    public void onDisable() {
        streak = 0;

        if (current != null) {
            current.stop();
            current = null;
        }
    }

    private void play(int streak) {
        if (mc.getSoundHandler() == null) {
            return;
        }

        Sound sound;

        if (mode.getValue() == Mode.MOMMY) {
            sound = nextMommySound();
        } else {
            if (streak > SOUNDS.length) {
                return;
            }

            sound = SOUNDS[streak - 1];
        }

        ResourceLocation location = sound.getResourceLocation();
        DynamicMusicSounds.ensureRegistered(mc, location, SoundCategory.MASTER, false);

        if (current != null && current != sound) {
            current.stop();
        }

        sound.play();
        current = sound;
    }

    private Sound nextMommySound() {
        if (mommyBag.isEmpty()) {
            List<Sound> shuffled = new ArrayList<>(List.of(MOMMY_SOUNDS));
            do {
                Collections.shuffle(shuffled, ThreadLocalRandom.current());
            } while (shuffled.size() > 1 && shuffled.get(0) == lastMommy);

            mommyBag.addAll(shuffled);
        }

        lastMommy = mommyBag.poll();
        return lastMommy;
    }

    private boolean isSelfDeath(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        String name = mc.thePlayer.getName().toLowerCase(Locale.ROOT);

        for (String phrase : HypixelDeathMessages.ALL_MESSAGES) {
            int index = lower.indexOf(phrase);

            if (index < 0) {
                continue;
            }

            String prefix = " " + lower.substring(0, index) + " ";
            return prefix.contains(" " + name + " ") || prefix.trim().startsWith("you ") || prefix.trim().equals("you");
        }

        return false;
    }
}