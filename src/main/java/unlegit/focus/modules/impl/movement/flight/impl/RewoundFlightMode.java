package unlegit.focus.modules.impl.movement.flight.impl;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.potion.Potion;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.movement.flight.FlightMode;
import unlegit.focus.utilities.impl.client.GameTimerUtils;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class RewoundFlightMode extends FlightMode {

    private boolean active;
    private double moveSpeed;
    private Double motionY;
    private int boostTick = Integer.MAX_VALUE;
    private int state;
    private boolean grounded;

    private boolean shouldWaitForGround() {
        if (grounded) {
            return false;
        }
        SpeedModule speed = Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class);
        if (!speed.isEnabled() || mc.thePlayer.onGround) {
            grounded = true;
            return false;
        }
        return true;
    }

    private void reset() {
        active = true;
        moveSpeed = 0.0D;
        motionY = null;
        boostTick = Integer.MAX_VALUE;
        state = 0;
        grounded = false;
        GameTimerUtils.set(1.0F);
    }
    

    private static double ncpBaseMoveSpeed(double base) {
        EntityPlayer player = mc.thePlayer;

        if (player != null && player.isPotionActive(Potion.moveSpeed)) {
            base *= 1.0D + 0.2D * (player.getActivePotionEffect(Potion.moveSpeed).getAmplifier() + 1);
        }

        return base;
    }

    private static double ncpBaseMoveSpeed() {
        return ncpBaseMoveSpeed(0.2873D);
    }

    private double currentSpeed() {
        return mc.thePlayer.isCollidedHorizontally || !MoveUtils.isMoving() ? ncpBaseMoveSpeed() : moveSpeed;
    }

    private void requestTimer() {
        boolean timer = FlightModule.rewoundTimer.getValue();
        float normal = timer ? 1.0766F : 1.0F;
        float boostTimer = FlightModule.rewoundBoostTimer.getValue().floatValue();
        int boostTicks = FlightModule.rewoundBoostTicks.getValue().intValue();
        float speed = boostTick < boostTicks && boostTimer > normal
                ? boostTimer - (boostTimer - normal) * boostTick / boostTicks
                : normal;

        if (boostTick < Integer.MAX_VALUE) {
            boostTick++;
        }

        GameTimerUtils.set(speed);
    }

    private void selfDamage() {
        EntityPlayer player = mc.thePlayer;
        double offset = 0.425D;
        int iterations = (int) Math.ceil(3.0D / offset);
        double x = player.posX;
        double y = player.posY;
        double z = player.posZ;

        for (int i = 0; i <= iterations; i++) {
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C04PacketPlayerPosition(x, y + offset, z, false));
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C04PacketPlayerPosition(x, y, z, i == iterations));
        }
    }

    private void tick() {
        if (!active) {
            reset();
        }

        EntityPlayer player = mc.thePlayer;
        double speed = FlightModule.rewoundSpeed.getValue().doubleValue();
        double decay = FlightModule.rewoundDecay.getValue().doubleValue();

        switch (state) {
            case 0:
                if (player.onGround) {
                    selfDamage();
                    state = 1;
                } else {
                    moveSpeed = ncpBaseMoveSpeed() * speed;
                    boostTick = 0;
                    requestTimer();
                    state = 5;
                }
                break;
            case 1:
                moveSpeed = ncpBaseMoveSpeed(0.3D);
                state = 2;
                break;
            case 2:
                moveSpeed = currentSpeed() * 2.149D;
                motionY = 0.3999D;
                state = 3;
                break;
            case 3:
                moveSpeed = ncpBaseMoveSpeed() * speed;
                boostTick = 0;
                requestTimer();
                state = 5;
                break;
            default:
                moveSpeed = currentSpeed() - currentSpeed() / decay;
                motionY = 0.0D;
                if (!PlayerUtils.isGroundWithin(1e-4D)) {
                    player.setPosition(player.posX, player.posY - 1e-14D, player.posZ);
                }
                requestTimer();
                break;
        }
    }

    @EventLink
    public void onUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null) return;
        if (!active) reset();
        if (shouldWaitForGround()) return;
        tick();
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;
        if (!active) reset();

        if (shouldWaitForGround()) {
            mc.thePlayer.motionX = 0.0;
            mc.thePlayer.motionZ = 0.0;
            event.setCancelled(true);
            return;
        }

        if (motionY != null) {
            mc.thePlayer.motionY = motionY;
            motionY = null;
        }

        double speed = Math.max(moveSpeed, ncpBaseMoveSpeed());

        if (MoveUtils.isMoving()) {
            MoveUtils.strafe(speed);
        } else {
            mc.thePlayer.motionX = 0.0;
            mc.thePlayer.motionZ = 0.0;
        }

        event.setCancelled(true);
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null) return;

        if (event.getPacket() instanceof S12PacketEntityVelocity velocity) {
            if (velocity.getEntityID() == mc.thePlayer.getEntityId()) {
                event.setCancelled(true);
            }
        } else if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            moveSpeed = ncpBaseMoveSpeed();
            boostTick = Integer.MAX_VALUE;
        }
    }

    @Override
    public void onDisable() {
        active = false;
        grounded = false;
        moveSpeed = 0.0D;
        motionY = null;
        boostTick = Integer.MAX_VALUE;
        state = 0;

        if (mc.thePlayer != null) {
            MoveUtils.stop();
        }
    }
}
