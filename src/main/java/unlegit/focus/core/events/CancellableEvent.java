package unlegit.focus.core.events;

import unlegit.focus.core.events.interfaces.Cancellable;
import unlegit.focus.core.events.interfaces.Event;

public abstract class CancellableEvent implements Event, Cancellable {

    private boolean cancelled;

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }
}
