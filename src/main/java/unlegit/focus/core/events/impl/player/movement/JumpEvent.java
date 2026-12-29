package unlegit.focus.core.events.impl.player.movement;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.events.CancellableEvent;

@Getter
@Setter
@AllArgsConstructor
public class JumpEvent extends CancellableEvent {
    private float jumpMotion;
    private float yaw;
}
