package unlegit.focus.modules.impl.combat.velocity.impl;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.server.*;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.components.impl.BadPacketsComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.combat.VelocityModule;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.FriendUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

import java.util.concurrent.LinkedBlockingDeque;

public class UniversalVelocityMode extends VelocityMode {

    private static final int MAX_REDUCTION_TICKS = 10;
    private static final int MAX_GROUND_WAIT_TICKS = 3;
    private static final int MAX_AIM_WAIT_TICKS = 2;
    private static final int JUMP_WINDOW_TICKS = 2;
    private static final int MIN_SPRINT_FOOD_LEVEL = 7;
    private static final int USE_ITEM_DELAY = 1;
    private static final double MIN_KNOCKBACK_SPEED = 0.1;
    private static final double MIN_RESIDUAL_SPEED = 0.05;
    private static final double ATTACK_SLOWDOWN = 0.6;
    private static final double AIR_FRICTION = 0.91;
    private static final double DISTANT_PLAYER_RANGE = 11.0;
    private static final double ROTATION_SPEED = 20.0;
    private static final double ATTACK_REACH = 3.0;
    private static final double ATTACK_ROTATION_SPEED = 60.0;

    private final LinkedBlockingDeque<Packet<?>> delayedPackets = new LinkedBlockingDeque<>();

    private volatile boolean forwardKeyForced;
    private volatile boolean jumpKeyForced;
    private volatile boolean sprintKeyForced;
    private volatile boolean delayingIncomingPackets;
    private volatile boolean forwardInputRequested;
    private volatile boolean attackReductionActive;
    private volatile boolean knockbackKeysOverridden;
    private volatile int attackReductionDurationTicks;
    private volatile int elapsedDelayTicks = -1;
    private volatile int ticksSinceKnockback = -1;
    private volatile boolean lastSentOnGround;
    private volatile boolean pendingKnockbackRotation;
    private boolean wasSprinting;
    private float knockbackOriginYaw;
    private float knockbackOriginPitch;
    private int reduceTicksCounter = -1;
    private int lastAttackTick = -1;
    private int aimWaitTicks;
    private boolean isCancellingAction;
    private Entity pendingAttack;
    private int useItemTicks;

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        Packet<?> packet = event.getPacket();

        if (packet instanceof S27PacketExplosion) {
            return;
        }

        if (packet instanceof S12PacketEntityVelocity velocityPacket
                && velocityPacket.getEntityID() == mc.thePlayer.getEntityId()) {
            VelocityModule module = VelocityModule.instance();

            if (velocityPacket.getMotionY() > 0) {
                attackReductionDurationTicks = simulateReduceTicks(
                        velocityPacket.getMotionX() / 8000.0,
                        velocityPacket.getMotionZ() / 8000.0);

                if (module.attackReduce.getValue() && module.reduceTicks.getValue() != 0.0D) {
                    reduceTicksCounter = 0;
                    aimWaitTicks = 0;
                }
            }

            if (!isFlightEnabled()) {
                handleKnockback(velocityPacket);
            }
        }

        if (delayingIncomingPackets && !isExemptFromDelay(packet)) {
            event.setCancelled(true);
            delayedPackets.add(packet);
        }
    }

    private void handleKnockback(S12PacketEntityVelocity velocityPacket) {
        double motionX = velocityPacket.getMotionX() / 8000.0;
        double motionY = velocityPacket.getMotionY() / 8000.0;
        double motionZ = velocityPacket.getMotionZ() / 8000.0;
        double horizontalSpeed = Math.hypot(motionX, motionZ);

        if (motionY <= 0.0
                || horizontalSpeed < MIN_KNOCKBACK_SPEED
                || mc.thePlayer.isOnLadder()
                || mc.thePlayer.isInWater()
                || mc.thePlayer.isInLava()) {
            return;
        }

        double directionX = -motionX / horizontalSpeed;
        double directionZ = -motionZ / horizontalSpeed;

        Vec3 knockbackOriginPosition = mc.thePlayer.getPositionVector().addVector(directionX, 0.0, directionZ);
        float[] originAngles = RotationUtils.getRotationsToVector(knockbackOriginPosition);
        knockbackOriginYaw = originAngles[0];
        knockbackOriginPitch = RotationComponent.rotations != null
                ? RotationComponent.rotations[1]
                : mc.thePlayer.rotationPitch;

        if (delayingIncomingPackets) {
            return;
        }

        if (VelocityModule.instance().packetDelayTicks.getValue() != 0.0
                && isEngaged(killAura())
                && !mc.thePlayer.isSprinting()
                && !wasSprinting) {
            delayingIncomingPackets = true;
            elapsedDelayTicks = 0;
            return;
        }

        startReduction();
    }

    private void startReduction() {
        if (lastSentOnGround && !scaffoldActive()) {
            pendingKnockbackRotation = true;
            forwardInputRequested = true;
        }

        attackReductionActive = true;
        ticksSinceKnockback = 0;
    }

    @EventLink
    public void onMove(MoveEvent event) {
        if (playerMovingBackward()) {
            return;
        }

        if (knockbackKeysOverridden || delayingIncomingPackets || forwardInputRequested) {
            event.setForward(1.0F);
        }
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (mc.thePlayer == null) {
            return;
        }

        Packet<?> packet = event.getPacket();

        if (packet instanceof C03PacketPlayer playerPacket) {
            lastSentOnGround = playerPacket.isOnGround();
        }

        if (packet instanceof C02PacketUseEntity useEntityPacket
                && useEntityPacket.getAction() == C02PacketUseEntity.Action.ATTACK) {
            lastAttackTick = mc.thePlayer.ticksExisted;
        }

        if (isCancellingAction && packet instanceof C07PacketPlayerDigging) {
            event.setCancelled(true);
        }
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        if (!delayingIncomingPackets) {
            return;
        }

        KillAuraModule killAura = killAura();
        double delay = VelocityModule.instance().packetDelayTicks.getValue();
        boolean delayElapsed = elapsedDelayTicks >= delay;
        boolean groundAligned = willLandNextTick() || elapsedDelayTicks >= delay + MAX_GROUND_WAIT_TICKS;

        if ((delayElapsed && groundAligned)
                || mc.thePlayer.isSprinting()
                || wasSprinting
                || mc.thePlayer.isPotionActive(Potion.moveSlowdown)
                || lastSentOnGround
                || !isEngaged(killAura)) {
            flushDelayedPackets();

            attackReductionActive = true;
            ticksSinceKnockback = 0;

            if (lastSentOnGround && !scaffoldActive()) {
                rotateTowardsKnockbackOrigin();
                forwardInputRequested = true;
            }

            delayingIncomingPackets = false;
            elapsedDelayTicks = -1;
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        KillAuraModule killAura = killAura();

        if (pendingKnockbackRotation) {
            pendingKnockbackRotation = false;
            rotateTowardsKnockbackOrigin();
        }

        if (ticksSinceKnockback >= 0) {
            ticksSinceKnockback++;
        }

        if (elapsedDelayTicks >= 0) {
            elapsedDelayTicks++;
        }

        if (ticksSinceKnockback >= MAX_REDUCTION_TICKS) {
            attackReductionActive = false;
            forwardInputRequested = false;
            ticksSinceKnockback = -1;
        }

        if (ticksSinceKnockback >= attackReductionDurationTicks) {
            attackReductionActive = false;
            forwardInputRequested = false;
        }

        updateOverriddenKeys();

        if (delayingIncomingPackets || knockbackKeysOverridden) {
            forwardInputRequested = true;
        }

        if (attackReductionActive && isEngaged(killAura)) {
            forwardInputRequested = true;
        }

        wasSprinting = mc.thePlayer.isSprinting();
        useItemTicks = mc.thePlayer.isUsingItem() ? 0 : useItemTicks + 1;

        VelocityModule module = VelocityModule.instance();

        if (!module.attackReduce.getValue()) {
            reduceTicksCounter = -1;
            pendingAttack = null;
            aimWaitTicks = 0;
            return;
        }

        if (pendingAttack != null && useItemTicks >= USE_ITEM_DELAY) {
            Entity target = pendingAttack;
            pendingAttack = null;

            if (mc.currentScreen == null
                    && isValidTarget(target)
                    && distanceToBox(target) <= ATTACK_REACH) {
                rotateTo(target);

                if (attackEntity(target)) {
                    aimWaitTicks = 0;
                } else if (++aimWaitTicks <= MAX_AIM_WAIT_TICKS) {
                    pendingAttack = target;
                } else {
                    aimWaitTicks = 0;
                }
            }

            return;
        }

        double attackBudget = Math.min(module.reduceTicks.getValue(), attackReductionDurationTicks);

        if (mc.currentScreen == null
                && reduceTicksCounter >= 0
                && reduceTicksCounter < attackBudget
                && airPush()) {
            reduceTicksCounter++;
        }
    }

    private void updateOverriddenKeys() {
        if (mc.currentScreen instanceof GuiInventory || mc.currentScreen instanceof GuiContainer) {
            return;
        }

        boolean windowOpen = ticksSinceKnockback >= 0
                && ticksSinceKnockback <= attackReductionDurationTicks
                && !scaffoldActive()
                && !playerMovingBackward();

        if (!windowOpen) {
            releaseOverriddenKeys();
            return;
        }

        knockbackKeysOverridden = true;

        if (ticksSinceKnockback <= JUMP_WINDOW_TICKS && lastSentOnGround && shouldJumpReset()) {
            mc.gameSettings.keyBindJump.setPressed(true);
            jumpKeyForced = true;
        } else if (jumpKeyForced) {
            restoreKey(mc.gameSettings.keyBindJump);
            jumpKeyForced = false;
        }

        mc.gameSettings.keyBindForward.setPressed(true);
        forwardKeyForced = true;

        if (canForceSprint()) {
            mc.gameSettings.keyBindSprint.setPressed(true);
            sprintKeyForced = true;
        } else if (sprintKeyForced) {
            restoreKey(mc.gameSettings.keyBindSprint);
            sprintKeyForced = false;
        }
    }

    private void releaseOverriddenKeys() {
        if (jumpKeyForced) {
            restoreKey(mc.gameSettings.keyBindJump);
            jumpKeyForced = false;
        }

        if (forwardKeyForced) {
            restoreKey(mc.gameSettings.keyBindForward);
            forwardKeyForced = false;
        }

        if (sprintKeyForced) {
            restoreKey(mc.gameSettings.keyBindSprint);
            sprintKeyForced = false;
        }

        knockbackKeysOverridden = false;
    }

    private void restoreKey(net.minecraft.client.settings.KeyBinding keyBinding) {
        keyBinding.setPressed(Keyboard.isKeyDown(keyBinding.getKeyCode()));
    }

    private boolean playerMovingBackward() {
        return Keyboard.isKeyDown(mc.gameSettings.keyBindBack.getKeyCode())
                && !Keyboard.isKeyDown(mc.gameSettings.keyBindForward.getKeyCode());
    }

    private boolean canForceSprint() {
        return mc.thePlayer.getFoodStats().getFoodLevel() >= MIN_SPRINT_FOOD_LEVEL
                && !mc.thePlayer.isUsingItem()
                && !mc.thePlayer.isSneaking()
                && !mc.thePlayer.isCollidedHorizontally
                && !mc.thePlayer.isPotionActive(Potion.blindness);
    }

    private boolean shouldJumpReset() {
        return findAttackTarget() == null;
    }

    private boolean willLandNextTick() {
        double motionY = mc.thePlayer.motionY;

        if (motionY >= 0.0) {
            return false;
        }

        AxisAlignedBB nextBox = mc.thePlayer.getEntityBoundingBox().offset(0.0, motionY, 0.0);

        return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, nextBox).isEmpty();
    }

    private int simulateReduceTicks(double motionX, double motionZ) {
        double speed = Math.hypot(motionX, motionZ);
        int ticks = 0;

        while (speed > MIN_RESIDUAL_SPEED && ticks < MAX_REDUCTION_TICKS) {
            speed *= ATTACK_SLOWDOWN * AIR_FRICTION;
            ticks++;
        }

        return Math.max(ticks, 1);
    }

    private void rotateTowardsKnockbackOrigin() {
        if (playerMovingBackward()) {
            return;
        }

        EntityLivingBase closestPlayer = findClosestPlayerInRange(attackRange());
        float targetPitch = closestPlayer != null
                ? RotationUtils.getRotationsToVector(RotationUtils.getHitVec3(closestPlayer))[1]
                : knockbackOriginPitch;

        RotationComponent.setRotations(new float[]{knockbackOriginYaw, targetPitch}, ROTATION_SPEED, RotationComponent.MoveFix.STRICT);
    }

    private boolean isEngaged(KillAuraModule killAura) {
        return hasTargetInRange(killAura) || findFarthestDistantPlayer() != null;
    }

    private boolean hasTargetInRange(KillAuraModule killAura) {
        double range = attackRange();

        if (killAura != null && killAura.isEnabled()) {
            return isValidTargetInRange(KillAuraModule.target, range);
        }

        MovingObjectPosition hit = RayCastUtils.rayCast(currentRotations(), range, 0.0F);

        return hit != null && hit.entityHit instanceof EntityLivingBase living && isValidTargetInRange(living, range);
    }

    private boolean isValidTargetInRange(EntityLivingBase target, double range) {
        return target != null
                && target != mc.thePlayer
                && target instanceof EntityPlayer
                && distanceToBox(target) <= range;
    }

    private EntityLivingBase findClosestPlayerInRange(double range) {
        EntityLivingBase closestPlayer = null;
        double closestDistance = range;

        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player == mc.thePlayer) {
                continue;
            }

            double distance = distanceToBox(player);

            if (distance <= closestDistance) {
                closestDistance = distance;
                closestPlayer = player;
            }
        }

        return closestPlayer;
    }

    private EntityLivingBase findFarthestDistantPlayer() {
        EntityLivingBase farthestPlayer = null;
        double farthestDistance = 0.0;

        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player == mc.thePlayer) {
                continue;
            }

            double distance = distanceToBox(player);

            if (distance >= DISTANT_PLAYER_RANGE && distance > farthestDistance) {
                farthestDistance = distance;
                farthestPlayer = player;
            }
        }

        return farthestPlayer;
    }

    private double distanceToBox(Entity entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double x = MathHelper.clamp_double(mc.thePlayer.posX, box.minX, box.maxX);
        double y = MathHelper.clamp_double(mc.thePlayer.posY, box.minY, box.maxY);
        double z = MathHelper.clamp_double(mc.thePlayer.posZ, box.minZ, box.maxZ);
        double deltaX = mc.thePlayer.posX - x;
        double deltaY = mc.thePlayer.posY - y;
        double deltaZ = mc.thePlayer.posZ - z;

        return Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
    }

    private double attackRange() {
        return KillAuraModule.attackDistance.getValue();
    }

    private float[] currentRotations() {
        return RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
    }

    private boolean isAimedAt(Entity target) {
        MovingObjectPosition hit = RayCastUtils.rayCast(currentRotations(), ATTACK_REACH, 0.0F);

        return hit != null && hit.entityHit == target;
    }

    private void rotateTo(Entity target) {
        RotationComponent.setRotations(RotationUtils.getRotationsToEntity(target), ATTACK_ROTATION_SPEED,
                RotationComponent.MoveFix.STRICT);
    }

    private boolean airPush() {
        if (lastAttackTick == mc.thePlayer.ticksExisted
                || !mc.thePlayer.isSprinting()
                || Math.hypot(mc.thePlayer.motionX, mc.thePlayer.motionZ) < MIN_RESIDUAL_SPEED) {
            return true;
        }

        EntityLivingBase target = findAttackTarget();

        if (target == null) {
            aimWaitTicks = 0;
            return true;
        }

        rotateTo(target);

        if (tryAttack(target)) {
            aimWaitTicks = 0;
            return true;
        }

        if (++aimWaitTicks > MAX_AIM_WAIT_TICKS) {
            aimWaitTicks = 0;
            return true;
        }

        return false;
    }

    private EntityLivingBase findAttackTarget() {
        KillAuraModule killAura = killAura();

        if (killAura != null && killAura.isEnabled()) {
            EntityLivingBase auraTarget = KillAuraModule.target;

            if (auraTarget != null && isValidTarget(auraTarget) && distanceToBox(auraTarget) <= ATTACK_REACH) {
                return auraTarget;
            }
        }

        EntityLivingBase closest = null;
        double closestDistance = ATTACK_REACH;

        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!isValidTarget(entity)) {
                continue;
            }

            double distance = distanceToBox(entity);

            if (distance <= closestDistance) {
                closest = (EntityLivingBase) entity;
                closestDistance = distance;
            }
        }

        return closest;
    }

    private boolean tryAttack(Entity target) {
        if (mc.thePlayer.isUsingItem()) {
            pendingAttack = target;
            return true;
        }

        return attackEntity(target);
    }

    private boolean attackEntity(Entity target) {
        if (mc.thePlayer == null
                || mc.playerController == null
                || !mc.thePlayer.isSprinting()
                || scaffoldActive()
                || !isAimedAt(target)) {
            return false;
        }

        KillAuraModule aura = killAura();

        if (aura != null
                && aura.isEnabled()
                && KillAuraModule.target != null
                && BadPacketsComponent.bad(false, true, true, true, false)) {
            return false;
        }

        isCancellingAction = true;

        try {
            // sent with clickMouse() instead of sendFixedAttack() to avoid triggering a possible reach false
            mc.clickMouse();
        } finally {
            isCancellingAction = false;
        }

        return true;
    }

    private boolean isValidTarget(Entity entity) {
        if (entity == mc.thePlayer || entity.isDead || !(entity instanceof EntityLivingBase living)) {
            return false;
        }

        if (living.getHealth() <= 0.0F || entity instanceof EntityArmorStand) {
            return false;
        }

        if (entity instanceof EntityPlayer player) {
            if (FriendUtils.isFriend(player.getGameProfile().getName())) {
                return false;
            }

            if (PlayerUtils.inTeam(mc.thePlayer, player)) {
                return false;
            }
        }

        return PlayerUtils.canSeeEntity(entity);
    }

    private boolean isExemptFromDelay(Packet<?> packet) {
        return packet instanceof S06PacketUpdateHealth
                || packet instanceof S08PacketPlayerPosLook
                || packet instanceof S29PacketSoundEffect
                || packet instanceof S02PacketChat
                || packet instanceof S45PacketTitle
                || packet instanceof S3EPacketTeams
                || packet instanceof S0BPacketAnimation animationPacket && animationPacket.getEntityID() != mc.thePlayer.getEntityId()
                || packet instanceof S2EPacketCloseWindow
                || packet instanceof S19PacketEntityStatus;
    }

    private KillAuraModule killAura() {
        return Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
    }

    private boolean scaffoldActive() {
        ScaffoldModule scaffold = Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);

        return scaffold != null && scaffold.isEnabled();
    }

    private boolean isFlightEnabled() {
        FlightModule flight = Focus.INSTANCE.getModuleManager().getModule(FlightModule.class);

        return flight != null && flight.isEnabled();
    }

    private void flushDelayedPackets() {
        Packet<?> packet;

        while ((packet = delayedPackets.poll()) != null) {
            PacketUtils.receiveSilentPacket(packet);
        }
    }

    @Override
    public void onDisable() {
        if (mc.gameSettings != null) {
            restoreKey(mc.gameSettings.keyBindJump);
            restoreKey(mc.gameSettings.keyBindForward);
            restoreKey(mc.gameSettings.keyBindSprint);
        }

        flushDelayedPackets();

        forwardKeyForced = false;
        jumpKeyForced = false;
        sprintKeyForced = false;
        delayingIncomingPackets = false;
        forwardInputRequested = false;
        attackReductionActive = false;
        knockbackKeysOverridden = false;
        attackReductionDurationTicks = 0;
        elapsedDelayTicks = -1;
        ticksSinceKnockback = -1;
        lastSentOnGround = false;
        pendingKnockbackRotation = false;
        wasSprinting = false;
        reduceTicksCounter = -1;
        lastAttackTick = -1;
        aimWaitTicks = 0;
        isCancellingAction = false;
        pendingAttack = null;
        useItemTicks = 0;
    }
}
