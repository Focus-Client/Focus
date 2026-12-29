package unlegit.focus.core.events.interfaces;

public interface Cancellable {
    boolean isCancelled();
    void setCancelled(boolean state);
}