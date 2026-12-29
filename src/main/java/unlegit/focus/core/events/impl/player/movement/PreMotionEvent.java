package unlegit.focus.core.events.impl.player.movement;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.events.CancellableEvent;

@Getter
@Setter
@AllArgsConstructor
public final class PreMotionEvent extends CancellableEvent {
    private double posX;
    private double posY;
    private double posZ;
    private float yaw;
    private float pitch;
    private boolean onGround;
    private boolean isSprinting;
}