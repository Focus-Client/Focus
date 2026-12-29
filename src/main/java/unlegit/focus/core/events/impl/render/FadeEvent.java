package unlegit.focus.core.events.impl.render;

import lombok.AllArgsConstructor;
import unlegit.focus.core.events.interfaces.Event;

@AllArgsConstructor
public final class FadeEvent implements Event {
    public final float alpha;
}
