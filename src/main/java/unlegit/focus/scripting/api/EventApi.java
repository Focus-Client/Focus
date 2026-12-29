package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.input.MouseOverEvent;
import unlegit.focus.core.events.impl.player.input.PlayerKillEvent;
import unlegit.focus.core.events.impl.player.input.SendChatEvent;
import unlegit.focus.core.events.impl.world.EntityUpdateEvent;
import unlegit.focus.core.events.impl.player.movement.HitSlowDownEvent;
import unlegit.focus.core.events.impl.player.movement.ItemSlowdownEvent;
import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.render.Render2DEvent;
import unlegit.focus.core.events.impl.render.RenderSkyEvent;
import unlegit.focus.core.events.interfaces.Cancellable;
import unlegit.focus.core.events.interfaces.Event;
import unlegit.focus.scripting.ScriptEvents;
import unlegit.focus.utilities.impl.client.PacketUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class EventApi extends ApiSource {

    @Override
    public String namespace() {
        return "event";
    }

    private static <T extends Event> T as(Class<T> type) {
        Event event = ScriptEvents.current();

        if (!type.isInstance(event)) {
            throw new IllegalStateException(event.getClass().getSimpleName() + " has no such field");
        }

        return type.cast(event);
    }

    private static Cancellable cancellable() {
        Event event = ScriptEvents.current();

        if (!(event instanceof Cancellable cancellable)) {
            throw new IllegalStateException(event.getClass().getSimpleName() + " can't be cancelled");
        }

        return cancellable;
    }

    private static boolean is(Class<? extends Event> type) {
        return type.isInstance(ScriptEvents.current());
    }

    private static Entity targetEntity() {
        Event event = ScriptEvents.current();

        if (event instanceof AttackEvent attack) {
            return attack.target;
        }

        if (event instanceof MouseOverEvent mouseOver) {
            MovingObjectPosition hit = mouseOver.getMovingObjectPosition();
            return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY ? hit.entityHit : null;
        }

        throw new IllegalStateException(event.getClass().getSimpleName() + " has no such field");
    }

    private static Entity eventEntity() {
        Event event = ScriptEvents.current();

        if (event instanceof PlayerKillEvent kill) {
            return kill.getEntity();
        }

        if (event instanceof EntityUpdateEvent update) {
            return update.getEntity();
        }

        throw new IllegalStateException(event.getClass().getSimpleName() + " has no such field");
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void cancel()", g -> cancellable().setCancelled(true));
        fn.accept("void setCancelled(bool)", g -> cancellable().setCancelled(boolArg(g, 0)));
        fn.accept("bool cancelled()", g -> bool(g, cancellable().isCancelled()));
        fn.accept("void delay(int)", g -> delay(g.getArgDWord(0)));

        fn.accept("double x()", g -> g.setReturnDouble(as(PreMotionEvent.class).getPosX()));
        fn.accept("double y()", g -> g.setReturnDouble(as(PreMotionEvent.class).getPosY()));
        fn.accept("double z()", g -> g.setReturnDouble(as(PreMotionEvent.class).getPosZ()));
        fn.accept("void setX(double)", g -> as(PreMotionEvent.class).setPosX(g.getArgDouble(0)));
        fn.accept("void setY(double)", g -> as(PreMotionEvent.class).setPosY(g.getArgDouble(0)));
        fn.accept("void setZ(double)", g -> as(PreMotionEvent.class).setPosZ(g.getArgDouble(0)));
        fn.accept("bool onGround()", g -> bool(g, as(PreMotionEvent.class).isOnGround()));
        fn.accept("void setOnGround(bool)", g -> as(PreMotionEvent.class).setOnGround(boolArg(g, 0)));
        fn.accept("bool sprinting()", g -> bool(g, as(PreMotionEvent.class).isSprinting()));
        fn.accept("void setSprinting(bool)", g -> as(PreMotionEvent.class).setSprinting(boolArg(g, 0)));
        fn.accept("float pitch()", g -> g.setReturnFloat(as(PreMotionEvent.class).getPitch()));
        fn.accept("void setPitch(float)", g -> as(PreMotionEvent.class).setPitch(g.getArgFloat(0)));

        fn.accept("float yaw()", g -> g.setReturnFloat(is(StrafeEvent.class) ? as(StrafeEvent.class).getYaw()
                : is(JumpEvent.class) ? as(JumpEvent.class).getYaw() : as(PreMotionEvent.class).getYaw()));
        fn.accept("void setYaw(float)", g -> {
            float yaw = g.getArgFloat(0);

            if (is(StrafeEvent.class)) {
                as(StrafeEvent.class).setYaw(yaw);
            } else if (is(JumpEvent.class)) {
                as(JumpEvent.class).setYaw(yaw);
            } else {
                as(PreMotionEvent.class).setYaw(yaw);
            }
        });

        fn.accept("float forward()", g -> g.setReturnFloat(is(StrafeEvent.class) ? as(StrafeEvent.class).getForward() : as(MoveEvent.class).getForward()));
        fn.accept("float strafe()", g -> g.setReturnFloat(is(StrafeEvent.class) ? as(StrafeEvent.class).getStrafe() : as(MoveEvent.class).getStrafe()));
        fn.accept("void setForward(float)", g -> {
            if (is(StrafeEvent.class)) {
                as(StrafeEvent.class).setForward(g.getArgFloat(0));
            } else {
                as(MoveEvent.class).setForward(g.getArgFloat(0));
            }
        });
        fn.accept("void setStrafe(float)", g -> {
            if (is(StrafeEvent.class)) {
                as(StrafeEvent.class).setStrafe(g.getArgFloat(0));
            } else {
                as(MoveEvent.class).setStrafe(g.getArgFloat(0));
            }
        });

        fn.accept("bool jump()", g -> bool(g, as(MoveEvent.class).isJump()));
        fn.accept("void setJump(bool)", g -> as(MoveEvent.class).setJump(boolArg(g, 0)));
        fn.accept("bool sneak()", g -> bool(g, as(MoveEvent.class).isSneak()));
        fn.accept("void setSneak(bool)", g -> as(MoveEvent.class).setSneak(boolArg(g, 0)));
        fn.accept("double sneakSlowDown()", g -> g.setReturnDouble(as(MoveEvent.class).getSneakSlowDownMultiplier()));
        fn.accept("void setSneakSlowDown(double)", g -> as(MoveEvent.class).setSneakSlowDownMultiplier(g.getArgDouble(0)));
        fn.accept("float friction()", g -> g.setReturnFloat(as(StrafeEvent.class).getFriction()));
        fn.accept("void setFriction(float)", g -> as(StrafeEvent.class).setFriction(g.getArgFloat(0)));
        fn.accept("void setSpeed(double)", g -> as(StrafeEvent.class).setSpeed(g.getArgDouble(0)));

        fn.accept("float jumpMotion()", g -> g.setReturnFloat(as(JumpEvent.class).getJumpMotion()));
        fn.accept("void setJumpMotion(float)", g -> as(JumpEvent.class).setJumpMotion(g.getArgFloat(0)));

        fn.accept("float slowForward()", g -> g.setReturnFloat(as(ItemSlowdownEvent.class).getForwardMultiplier()));
        fn.accept("float slowStrafe()", g -> g.setReturnFloat(as(ItemSlowdownEvent.class).getStrafeMultiplier()));
        fn.accept("void setSlowForward(float)", g -> as(ItemSlowdownEvent.class).setForwardMultiplier(g.getArgFloat(0)));
        fn.accept("void setSlowStrafe(float)", g -> as(ItemSlowdownEvent.class).setStrafeMultiplier(g.getArgFloat(0)));

        fn.accept("double hitSlowDown()", g -> g.setReturnDouble(as(HitSlowDownEvent.class).getSlowDown()));
        fn.accept("void setHitSlowDown(double)", g -> as(HitSlowDownEvent.class).setSlowDown(g.getArgDouble(0)));
        fn.accept("bool hitSprint()", g -> bool(g, as(HitSlowDownEvent.class).isSprint()));
        fn.accept("void setHitSprint(bool)", g -> as(HitSlowDownEvent.class).setSprint(boolArg(g, 0)));

        fn.accept("string message()", g -> g.setReturnString(as(SendChatEvent.class).message));
        fn.accept("void setMessage(const string &in)", g -> as(SendChatEvent.class).message = g.getArgString(0));
        fn.accept("int key()", g -> g.setReturnDWord(as(KeyPressEvent.class).getKey()));

        fn.accept("string packet()", g -> g.setReturnString(packetName()));
        fn.accept("Entity@ target()", g -> g.setReturnObject(EntityType.handle(targetEntity())));
        fn.accept("Entity@ entity()", g -> g.setReturnObject(EntityType.handle(eventEntity())));
        fn.accept("double range()", g -> g.setReturnDouble(as(MouseOverEvent.class).getRange()));
        fn.accept("void setRange(double)", g -> as(MouseOverEvent.class).setRange(g.getArgDouble(0)));
        fn.accept("float expand()", g -> g.setReturnFloat(as(MouseOverEvent.class).getExpand()));
        fn.accept("void setExpand(float)", g -> as(MouseOverEvent.class).setExpand(g.getArgFloat(0)));

        fn.accept("float partialTicks()", g -> g.setReturnFloat(is(RenderSkyEvent.class)
                ? as(RenderSkyEvent.class).getPartialTicks() : as(Render2DEvent.class).partialTicks));
    }

    private static String packetName() {
        Event event = ScriptEvents.current();

        if (event instanceof ClientPacketEvent client) {
            return client.getPacket().getClass().getSimpleName();
        }

        if (event instanceof ServerPacketEvent server) {
            return server.getPacket().getClass().getSimpleName();
        }

        throw new IllegalStateException(event.getClass().getSimpleName() + " has no packet");
    }

    private static void delay(int ms) {
        Event event = ScriptEvents.current();

        // same packet obj
        if (event instanceof ServerPacketEvent server) {
            Packet<?> packet = server.getPacket();
            cancellable().setCancelled(true);
            after(ms, () -> PacketUtils.receiveSilentPacket(packet));
            return;
        }

        if (event instanceof ClientPacketEvent client) {
            Packet<?> packet = client.getPacket();
            cancellable().setCancelled(true);
            after(ms, () -> PacketUtils.sendSilentPacket(packet));
            return;
        }

        throw new IllegalStateException(event.getClass().getSimpleName() + " can't be delayed, only onClientPacket/onServerPacket");
    }

    private static void after(int ms, Runnable task) {
        Thread thread = new Thread(() -> {
            try {
                Thread.sleep(Math.max(0, ms));
            } catch (InterruptedException ignored) {
                return;
            }

            task.run();
        }, "focus-event-delay");

        thread.setDaemon(true);
        thread.start();
    }
}
