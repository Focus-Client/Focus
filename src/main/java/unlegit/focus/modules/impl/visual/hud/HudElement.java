package unlegit.focus.modules.impl.visual.hud;

import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.LeftClickEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.modules.impl.visual.HudModule;

import java.awt.geom.Rectangle2D;
import java.util.List;

public interface HudElement {

    default boolean isEnabled(HudModule hud) {
        return true;
    }

    void render(HudContext context);

    default List<Rectangle2D> notificationAreas() {
        return List.of();
    }

    default void reset() {
    }

    default void disable() {
    }

    default void onKeyPress(KeyPressEvent event) {
    }

    default void onWorldJoin(WorldJoinEvent event) {
    }

    default void onServerPacket(ServerPacketEvent event) {
    }

    default void onPlayerKill(PlayerKillEvent event) {
    }

    default void onLeftClick(LeftClickEvent event) {
    }

    default void onRightClick(RightClickEvent event) {
    }

    default void onScroll(int mouseX, int mouseY, int wheelDelta) {
    }
}
