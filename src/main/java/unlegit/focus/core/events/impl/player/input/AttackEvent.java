package unlegit.focus.core.events.impl.player.input;

import lombok.AllArgsConstructor;
import net.minecraft.entity.EntityLivingBase;
import unlegit.focus.core.events.CancellableEvent;

@AllArgsConstructor
public class AttackEvent extends CancellableEvent {
    public EntityLivingBase target;
}
