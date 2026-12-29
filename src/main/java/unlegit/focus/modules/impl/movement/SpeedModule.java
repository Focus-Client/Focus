package unlegit.focus.modules.impl.movement;

import lombok.Getter;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.ModeHelper;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.movement.speed.NcpSpeedMode;
import unlegit.focus.modules.impl.movement.speed.NcpSpeedMode.NcpMode;
import unlegit.focus.modules.impl.movement.speed.SpeedMode;
import unlegit.focus.modules.impl.movement.speed.VerusSpeedMode;
import unlegit.focus.modules.impl.movement.speed.VerusSpeedMode.VerusMode;
import unlegit.focus.modules.impl.movement.speed.impl.*;

public class SpeedModule extends Module {
    public SpeedModule() {
        super("Speed", "Makes you move really fast like flash", ModuleCategory.MOVEMENT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.POLAR_FRICTION);

    public enum Mode {
        POLAR_FRICTION("Polar Friction", new PolarFrictionSpeedMode()),
        LEGIT("Legit", new LegitSpeedMode()),
        INTAVE("Intave", new IntaveSpeedMode()),
        VERUS("Verus", new VerusSpeedMode()),
        REWOUND("Rewound", new RewoundSpeedMode()),
        NCP("NCP", new NcpSpeedMode()),
        VULCAN_TIMER("Vulcan Timer", new VulcanTimerSpeedMode()),
        GROUND_STRAFE("Ground Strafe", new GroundStrafeSpeedMode()),
        STRAFE("Strafe", new StrafeSpeedMode()),
        VANILLA("Vanilla", new VanillaSpeedMode());

        private final String string;
        private final SpeedMode instance;

        Mode(String string, SpeedMode instance) {
            this.string = string;
            this.instance = instance;
        }

        public String toString() {
            return this.string;
        }

        public SpeedMode instance() {
            return this.instance;
        }
    }

    private final ModeHelper<Mode, SpeedMode> helper = new ModeHelper<>(mode, Mode::instance, SpeedMode::onDisable);
    @Getter
    public static final NumberSetting speed = number("Speed", 0.9, 0.1, 5.0, 0.1, () -> mode.getValue() == Mode.VANILLA);
    public static final ModeSetting<NcpMode> ncpMode = mode("NCP Mode", NcpMode.FAST_HOP, () -> mode.getValue() == Mode.NCP);
    public static final NumberSetting ncpSpeedMultiplier = number("Extra Speed Multiplier", 0.4, 0.0, 1.0, 0.01, () -> mode.getValue() == Mode.NCP && ncpMode.getValue() == NcpMode.OLD_HOP);
    public static final ModeSetting<VerusMode> verusMode = mode("Verus Mode", VerusMode.GROUND, () -> mode.getValue() == Mode.VERUS);

    @Override
    public void onEnable() {
        helper.enable();
    }

    public static boolean rewoundFlightActive() {
        return Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled() && FlightModule.mode.getValue() == FlightModule.Mode.REWOUND;
    }

    @Override
    public void onDisable() {
        if (!rewoundFlightActive()) {
            mc.timer.timerSpeed = 1.0F;
        }
        helper.disable();
    }

    @EventLink
    public void onTick(TickEvent event) {
        setCancelled(Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled());
        helper.tick(this);
    }
}
