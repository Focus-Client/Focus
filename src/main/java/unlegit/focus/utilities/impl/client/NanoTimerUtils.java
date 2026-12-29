package unlegit.focus.utilities.impl.client;

import unlegit.focus.utilities.intefaces.ITimer;
// yo wassup its 3 am and im too lazy to refactor all timer stuff so instead claude made ts

public class NanoTimerUtils implements ITimer {

    private long start = System.nanoTime();

    @Override
    public long getTime() {
        return (System.nanoTime() - start) / 1_000_000L;
    }

    @Override
    public double getTimeExact() {
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    @Override
    public void reset() {
        start = System.nanoTime();
    }
}
