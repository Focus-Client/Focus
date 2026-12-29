package unlegit.focus.core.events.impl.render;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.entity.player.EntityPlayer;
import unlegit.focus.core.events.interfaces.Event;

@Getter
@Setter
@AllArgsConstructor
public class PlayerModelEvent implements Event {
    private final EntityPlayer player;
    private final ModelPlayer model;
}
