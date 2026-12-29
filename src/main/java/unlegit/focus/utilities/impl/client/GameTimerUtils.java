package unlegit.focus.utilities.impl.client;

import lombok.Getter;
import unlegit.focus.utilities.intefaces.IMinecraft;

public final class GameTimerUtils implements IMinecraft {

    @Getter
    private static float speed = 1.0f;

    private GameTimerUtils() {
    }

    public static void set(float value) {
        speed = value;
        mc.timer.timerSpeed = value;
    }

    public static void reset() {
        set(1.0f);
    }

}
