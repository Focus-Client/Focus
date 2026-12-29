package unlegit.focus.modules.impl.combat;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.ModeHelper;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;
import unlegit.focus.modules.impl.combat.velocity.impl.*;

public final class VelocityModule extends Module {

    public VelocityModule() {
        super("Velocity", "Stops knockback or reduces it", ModuleCategory.COMBAT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.CANCEL);
    public static final BoolSetting ignoreOnFire = bool("Ignore On Fire", true);
    public static final NumberSetting xModify = number("Velocity X Modifier", 0.0, -5.0, 5.0, 1.0, () -> mode.getValue() == Mode.MOTION);
    public static final NumberSetting yModify = number("Velocity Y Modifier", 1.0, -5.0, 5.0, 1.0, () -> mode.getValue() == Mode.MOTION);
    public static final NumberSetting zModify = number("Velocity Z Modifier", 0.0, -5.0, 5.0, 1.0, () -> mode.getValue() == Mode.MOTION);
    public static final ModeSetting<IntaveMode> intaveMode = new ModeSetting<>("Intave Mode", IntaveMode.INTAVE_NEW, () -> mode.getValue() == Mode.INTAVE);
    public static final BoolSetting attackReduce = bool("Attack Reduce", true, () -> mode.getValue() == Mode.LEGIT || mode.getValue() == Mode.UNIVERSAL);
    public static final NumberSetting reduceTicks = number("Reduce Ticks", 2.0, 1.0, 3.0, 1.0, () -> (mode.getValue() == Mode.LEGIT || mode.getValue() == Mode.UNIVERSAL) && attackReduce.getValue());
    public static final NumberSetting packetDelayTicks = number("Packet Delay Ticks", 4.0, 0.0, 20.0, 1.0, () -> mode.getValue() == Mode.UNIVERSAL);
    public static final NumberSetting stasisTicks = number("Stasis Ticks", 2.0, 1.0, 10.0, 1.0, () -> mode.getValue() == Mode.STASIS);

    public enum Mode {
        LEGIT("Legit", new LegitVelocityMode()),
        INTAVE("Intave", new IntaveVelocityMode()),
        CANCEL("Cancel", new CancelVelocityMode()),
        MOTION("Motion", new MotionVelocityMode()),
        UNIVERSAL("Universal", new UniversalVelocityMode()),
        STASIS("Stasis", new StasisVelocityMode());

        private final String name;
        private final VelocityMode instance;

        Mode(String name, VelocityMode instance) {
            this.name = name;
            this.instance = instance;
        }

        public String toString() {
            return name;
        }

        public VelocityMode instance() {
            return this.instance;
        }
    }

    public enum IntaveMode {
        INTAVE_NEW("Intave New"),
        INTAVE_OLD("Intave Old");

        public final String name;

        IntaveMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public static VelocityModule instance() {
        return Focus.INSTANCE.getModuleManager().getModule(VelocityModule.class);
    }

    private final ModeHelper<Mode, VelocityMode> helper = new ModeHelper<>(mode, Mode::instance, VelocityMode::onDisable);

    @Override
    public void onEnable() {
        helper.enable();
    }

    @Override
    public void onDisable() {
        helper.disable();
    }

    @EventLink
    public void onTick(TickEvent event) {
        helper.tick(this);
    }
}
