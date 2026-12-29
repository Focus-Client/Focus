package unlegit.focus.core.events.impl.render;

import unlegit.focus.core.events.CancellableEvent;

public class RenderSkyEvent extends CancellableEvent {

    private final float partialTicks;

    public RenderSkyEvent(float partialTicks) {
        this.partialTicks = partialTicks;
    }

    public float getPartialTicks() {
        return partialTicks;
    }
}