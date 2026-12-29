package unlegit.focus.core.events.impl.client;

import unlegit.focus.core.events.interfaces.Event;

public final class KeyPressEvent implements Event {

    private final int key;

    public KeyPressEvent(int key) {
        this.key = key;
    }

    public int getKey() {
        return key;
    }

}
