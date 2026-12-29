package unlegit.focus.core.events.impl.client;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@Setter
@AllArgsConstructor
public final class TimeManipulateEvent implements Event {
    private long time;
}
