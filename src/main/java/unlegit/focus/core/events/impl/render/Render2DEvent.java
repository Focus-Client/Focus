package unlegit.focus.core.events.impl.render;

import lombok.AllArgsConstructor;
import unlegit.focus.core.events.interfaces.Event;

@AllArgsConstructor
public final class Render2DEvent implements Event {
    public final float partialTicks;
}
