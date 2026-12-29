package unlegit.focus.core.events.impl.player.input;

import lombok.AllArgsConstructor;
import unlegit.focus.core.events.CancellableEvent;

@AllArgsConstructor
public final class SendChatEvent extends CancellableEvent {
    public String message;
}
