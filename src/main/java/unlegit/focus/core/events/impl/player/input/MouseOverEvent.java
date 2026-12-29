package unlegit.focus.core.events.impl.player.input;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@Setter
public class MouseOverEvent implements Event {

    public MouseOverEvent(double range, float expand) {
        this.range = range;
        this.expand = expand;
    }

    private double range;
    private float expand;
    private MovingObjectPosition movingObjectPosition;

}