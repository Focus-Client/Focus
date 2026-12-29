package unlegit.focus.core.events.impl.world;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.entity.Entity;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@AllArgsConstructor
public final class EntityUpdateEvent implements Event {
    private final Entity entity;
}
