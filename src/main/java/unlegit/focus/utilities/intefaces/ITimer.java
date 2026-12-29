package unlegit.focus.utilities.intefaces;

// yo wassup its 3 am and im too lazy to refactor all timer stuff so instead claude made ts
public interface ITimer {

    /** Milliseconds since the last reset. */
    long getTime();

    /** Milliseconds since the last reset, with sub millisecond precision where the implementation has it. */
    default double getTimeExact() {
        return getTime();
    }

    void reset();

    default boolean hasTimeElapsed(double delay) {
        return getTimeExact() >= delay;
    }

    default boolean hasTimeElapsed(double delay, boolean reset) {
        if (hasTimeElapsed(delay)) {
            if (reset) {
                reset();
            }
            return true;
        }
        return false;
    }
}
