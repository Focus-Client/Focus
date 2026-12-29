package unlegit.focus.utilities.impl.client;

import unlegit.focus.utilities.intefaces.ITimer;
// yo wassup its 3 am and im too lazy to refactor all timer stuff so instead claude made ts

public class TimerUtils implements ITimer {
    public long time = System.currentTimeMillis();

    public boolean hasTimeElapsed(double delay, boolean reset) {
        if ((double) (System.currentTimeMillis() - this.time) >= delay) {
            if (reset) {
                this.reset();
            }
            return true;
        }
        return false;
    }

    public boolean hasTimeElapsed(double delay) {
        return (double) (System.currentTimeMillis() - this.time) >= delay;
    }

    @Override
    public long getTime() {
        return System.currentTimeMillis() - this.time;
    }

    @Override
    public void reset() {
        this.time = System.currentTimeMillis();
    }

    public void setTime(long time) {
        this.time = time;
    }

    public boolean stopAfter(long time, boolean reset) {
        if (this.time > System.currentTimeMillis()) {
            this.time = System.currentTimeMillis();
        }

        if (System.currentTimeMillis() - this.time > time) {
            if (reset) {
                reset();
            }
            return true;
        } else {
            return false;
        }
    }
}
