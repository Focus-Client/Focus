package unlegit.focus.modules.impl.player;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.modules.ModeHelper;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.nofall.NoFallMode;
import unlegit.focus.modules.impl.player.nofall.impl.*;

public class NoFallModule extends Module {
    public NoFallModule() {
        super("No Fall", "Prevents fall damage.", ModuleCategory.PLAYER);
    }

    public static final ModeSetting<NoFallModule.Mode> mode = mode("Mode", Mode.ROUNDING);
    public static final BoolSetting vulcanAndVerus = bool("Vulcan & Verus", true, () -> mode.getValue() == Mode.PACKET);

    public enum Mode {
        CLUTCH("Clutch", new ClutchNoFallMode()),
        PACKET("Packet", new PacketNoFallMode()),
        NO_GROUND("No Ground", new NoGroundNoFallMode()),
        SET_GROUND("Set Ground", new SetGroundNoFallMode()),
        ROUNDING("Rounding", new RoundingNoFallMode()),
        CHUNK_LOAD("Chunk Load", new ChunkLoadNoFallMode());

        private final String string;
        private final NoFallMode instance;

        Mode(String string, NoFallMode instance) {
            this.string = string;
            this.instance = instance;
        }

        public String toString() {
            return this.string;
        }

        public NoFallMode instance() {
            return this.instance;
        }
    }

    private final ModeHelper<NoFallModule.Mode, NoFallMode> helper = new ModeHelper<>(mode, NoFallModule.Mode::instance, NoFallMode::onDisable);

    @Override
    public void onEnable() {
        helper.enable();
    }

    @Override
    public void onDisable() {
        mc.timer.timerSpeed = 1.0F;
        helper.disable();
    }

    @EventLink
    public void onTick(TickEvent event) {
        helper.tick(this);
    }
}
