package unlegit.focus.core.events.impl.player.movement;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@Setter
@AllArgsConstructor
public class MoveEvent implements Event {
    private float forward, strafe;
    private boolean jump, sneak;
    private double sneakSlowDownMultiplier;
}