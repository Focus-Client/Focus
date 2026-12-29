package unlegit.focus.core.events.impl.client;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.network.Packet;
import unlegit.focus.core.events.CancellableEvent;

@AllArgsConstructor
@Setter @Getter
public final class ServerPacketEvent extends CancellableEvent {

    private Packet<?> packet;
}
