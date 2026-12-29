package unlegit.focus.scripting;

import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.input.LeftClickEvent;
import unlegit.focus.core.events.impl.player.input.MiddleClickEvent;
import unlegit.focus.core.events.impl.player.input.MouseOverEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.events.impl.player.input.SendChatEvent;
import unlegit.focus.core.events.impl.player.movement.HitSlowDownEvent;
import unlegit.focus.core.events.impl.player.movement.ItemSlowdownEvent;
import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.state.BlockCollisionEvent;
import unlegit.focus.core.events.impl.player.state.PlayerDamageEvent;
import unlegit.focus.core.events.impl.player.state.PlayerDeathEvent;
import unlegit.focus.core.events.impl.player.update.OnLookEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.render.Render2DEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.events.impl.render.RenderSkyEvent;
import unlegit.focus.core.events.impl.world.EntityUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.events.interfaces.Event;

import java.util.List;


// Will he perform when he has money right in front of him?
public final class ScriptEvents {

    public record Entry(Class<? extends Event> type, String declaration) {
    }

    public static final List<Entry> ALL = List.of(
            new Entry(TickEvent.class, "void onTick()"),
            new Entry(PreUpdateEvent.class, "void onPreUpdate()"),
            new Entry(PreMotionEvent.class, "void onPreMotion()"),
            new Entry(PostMotionEvent.class, "void onPostMotion()"),
            new Entry(MoveEvent.class, "void onMove()"),
            new Entry(StrafeEvent.class, "void onStrafe()"),
            new Entry(JumpEvent.class, "void onJump()"),
            new Entry(OnLookEvent.class, "void onLook()"),
            new Entry(ItemSlowdownEvent.class, "void onItemSlowdown()"),
            new Entry(HitSlowDownEvent.class, "void onHitSlowDown()"),
            new Entry(BlockCollisionEvent.class, "void onBlockCollision()"),
            new Entry(ClientPacketEvent.class, "void onClientPacket()"),
            new Entry(ServerPacketEvent.class, "void onServerPacket()"),
            new Entry(AttackEvent.class, "void onAttack()"),
            new Entry(LeftClickEvent.class, "void onLeftClick()"),
            new Entry(RightClickEvent.class, "void onRightClick()"),
            new Entry(MiddleClickEvent.class, "void onMiddleClick()"),
            new Entry(MouseOverEvent.class, "void onMouseOver()"),
            new Entry(SendChatEvent.class, "void onSendChat()"),
            new Entry(KeyPressEvent.class, "void onKeyPress()"),
            new Entry(PlayerKillEvent.class, "void onKill()"),
            new Entry(PlayerDamageEvent.class, "void onDamage()"),
            new Entry(PlayerDeathEvent.class, "void onDeath()"),
            new Entry(EntityUpdateEvent.class, "void onEntityUpdate()"),
            new Entry(WorldJoinEvent.class, "void onWorldJoin()"),
            new Entry(Render2DEvent.class, "void onRender2D()"),
            new Entry(Render3DEvent.class, "void onRender3D()"),
            new Entry(RenderSkyEvent.class, "void onRenderSky()")
    );

    // take a wild fucking guess
    static Event current;

    private ScriptEvents() {
    }

    public static Event current() {
        if (current == null) {
            throw new IllegalStateException("event:: only works inside an event handler like onPreMotion()");
        }

        return current;
    }
}
