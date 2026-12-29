package unlegit.focus.core.events.impl.client;

import unlegit.focus.core.events.interfaces.Event;

public final class MouseScrollEvent implements Event {

    private final int wheel;

    public MouseScrollEvent(int wheel) {
        this.wheel = wheel;
    }

    public int getWheel() {
        return wheel;
    }
}