package unlegit.focus.modules.impl.movement;

import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.ModeHelper;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.movement.flight.FlightMode;
import unlegit.focus.modules.impl.movement.flight.impl.MotionFlightMode;
import unlegit.focus.modules.impl.movement.flight.impl.RewoundFlightMode;
import unlegit.focus.utilities.impl.client.GameTimerUtils;

public class FlightModule extends Module {
    public FlightModule() {
        super("Flight", "Allows you to FLYYYYY!", ModuleCategory.MOVEMENT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.MOTION);
    public static final NumberSetting motionSpeed = number("Motion Speed", 0.9, 0.1, 5.0, 0.1, () -> mode.getValue() == Mode.MOTION);
    public static final NumberSetting rewoundSpeed = number("Rewound Speed", 4.2, 3.5, 5.5, 0.1, () -> mode.getValue() == Mode.REWOUND);
    public static final NumberSetting rewoundDecay = number("Rewound Decay", 159, 159, 600, 1, () -> mode.getValue() == Mode.REWOUND);
    public static final NumberSetting rewoundBoostTimer = number("Rewound Boost Timer", 2.0, 1.0, 3.5, 0.1, () -> mode.getValue() == Mode.REWOUND);
    public static final NumberSetting rewoundBoostTicks = number("Rewound Boost Ticks", 15, 1, 40, 1, () -> mode.getValue() == Mode.REWOUND);
    public static final BoolSetting rewoundTimer = bool("Rewound Timer", false, () -> mode.getValue() == Mode.REWOUND);

    public enum Mode {
        MOTION("Motion", new MotionFlightMode()),
        REWOUND("Rewound", new RewoundFlightMode());

        private final String string;
        private final FlightMode instance;

        Mode(String string, FlightMode instance) {
            this.string = string;
            this.instance = instance;
        }

        public String toString() {
            return this.string;
        }

        public FlightMode instance() {
            return this.instance;
        }
    }

    private final ModeHelper<Mode, FlightMode> helper = new ModeHelper<>(mode, Mode::instance, FlightMode::onDisable);

    @Override
    public void onEnable() {
        if (mode.getValue() == Mode.REWOUND) {
            GameTimerUtils.set(1.0F);
        }
        helper.enable();
    }

    @Override
    public void onDisable() {
        GameTimerUtils.reset();
        helper.disable();
    }

    @EventLink
    public void onTick(TickEvent event) {
        helper.tick(this);
    }
}
