package unlegit.focus.core.events.impl.player.update;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@Setter
@AllArgsConstructor
public final class OnLookEvent implements Event {
    private float[] rotation;
}
