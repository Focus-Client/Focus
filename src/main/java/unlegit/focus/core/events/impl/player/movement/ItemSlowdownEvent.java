package unlegit.focus.core.events.impl.player.movement;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import unlegit.focus.core.events.CancellableEvent;

@Getter
@Setter
@AllArgsConstructor
public class ItemSlowdownEvent extends CancellableEvent {
    private float strafeMultiplier;
    private float forwardMultiplier;
    private boolean useItem;
    private boolean sprintModification;
}