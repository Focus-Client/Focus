package unlegit.focus.core.events.impl.player.input;

import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.entity.Entity;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@AllArgsConstructor
public final class PlayerKillEvent implements Event {
    Entity entity;
}