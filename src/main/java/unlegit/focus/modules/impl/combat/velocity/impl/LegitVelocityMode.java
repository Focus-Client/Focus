package unlegit.focus.modules.impl.combat.velocity.impl;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.components.impl.BadPacketsComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.combat.VelocityModule;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.FriendUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

public class LegitVelocityMode extends VelocityMode {

    private static final double CLOSE_RANGE = 3.0D;
    private static final double ROTATION_SPEED = 10.0D;
    private static final int USE_ITEM_DELAY = 1;

    private int reduceTicksCounter = -1;
    private int lastAttackTick = -1;
    private boolean shouldJump;
    private boolean isCancellingAction;
    private Entity pendingAttack;
    private int useItemTicks;

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        this.useItemTicks = mc.thePlayer.isUsingItem() ? 0 : this.useItemTicks + 1;

        if (!VelocityModule.instance().attackReduce.getValue()) {
            this.reduceTicksCounter = -1;
            this.pendingAttack = null;
            return;
        }

        if (this.pendingAttack != null && this.useItemTicks >= USE_ITEM_DELAY) {
            Entity target = this.pendingAttack;
            this.pendingAttack = null;

            if (mc.currentScreen == null && isValidTarget(target)
                    && mc.thePlayer.getDistanceToEntity(target) <= 3) {
                rotateTo(target);
                attackEntity(target);
            }

            return;
        }

        if (mc.currentScreen == null && this.reduceTicksCounter >= 0
                && this.reduceTicksCounter < VelocityModule.instance().reduceTicks.getValue()) {
            this.reduceTicksCounter++;
            airPush();
        }
    }

    private void rotateTo(Entity target) {
        RotationComponent.setRotations(RotationUtils.getRotationsToEntity(target), ROTATION_SPEED,
                RotationComponent.MoveFix.SILENT);
    }

    private void airPush() {
        if (this.lastAttackTick == mc.thePlayer.ticksExisted) {
            return;
        }

        EntityLivingBase furthest = findFurthestLiving(3);
        if (furthest != null) {
            rotateTo(furthest);
            tryAttack(furthest);
            return;
        }

        EntityLivingBase closest = findClosestLiving(CLOSE_RANGE);
        if (!(closest instanceof EntityPlayer)) {
            return;
        }

        rotateTo(closest);
        tryAttack(closest);
    }

    private void tryAttack(Entity target) {
        if (mc.thePlayer.isUsingItem()) {
            this.pendingAttack = target;
            return;
        }

        attackEntity(target);
    }

    private void attackEntity(Entity target) {
        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        if (aura != null && aura.isEnabled() && KillAuraModule.target != null && BadPacketsComponent.bad(false, true, true, true, false)) {
            return;
        }

        if (mc.thePlayer == null || mc.playerController == null || Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) {
            return;
        }

        this.isCancellingAction = true;
        PacketUtils.sendPacket(new C0APacketAnimation());
        mc.playerController.attackEntity(mc.thePlayer, target);
        this.isCancellingAction = false;
    }

    private EntityLivingBase findFurthestLiving(double range) {
        EntityLivingBase furthest = null;
        double furthestDistance = 0.0D;

        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!isValidTarget(entity)) {
                continue;
            }
            double distance = mc.thePlayer.getDistanceToEntity(entity);
            if (distance > range) {
                continue;
            }
            if (furthest == null || distance > furthestDistance) {
                furthest = (EntityLivingBase) entity;
                furthestDistance = distance;
            }
        }

        return furthest;
    }

    private EntityLivingBase findClosestLiving(double range) {
        EntityLivingBase closest = null;
        double closestDistance = range;

        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!isValidTarget(entity)) {
                continue;
            }
            double distance = mc.thePlayer.getDistanceToEntity(entity);
            if (distance < closestDistance) {
                closest = (EntityLivingBase) entity;
                closestDistance = distance;
            }
        }

        return closest;
    }

    private boolean isValidTarget(Entity entity) {
        if (entity == mc.thePlayer || entity.isDead || !(entity instanceof EntityLivingBase)) {
            return false;
        }
        if (((EntityLivingBase) entity).getHealth() <= 0.0F) {
            return false;
        }
        if (entity instanceof EntityArmorStand) {
            return false;
        }
        if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            if (FriendUtils.isFriend(player.getGameProfile().getName())) {
                return false;
            }
            if (PlayerUtils.inTeam(mc.thePlayer, player)) {
                return false;
            }
        }

        return PlayerUtils.canSeeEntity(entity);
    }

    @EventLink
    public void onPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null) {
            return;
        }
        if (!(event.getPacket() instanceof S12PacketEntityVelocity)) {
            return;
        }

        S12PacketEntityVelocity packet = (S12PacketEntityVelocity) event.getPacket();
        if (packet.getEntityID() != mc.thePlayer.getEntityId()) {
            return;
        }

        if (packet.getMotionY() <= 0) {
            return;
        }


        if (VelocityModule.instance().attackReduce.getValue() && VelocityModule.instance().reduceTicks.getValue() != 0.0D) {
            this.reduceTicksCounter = 0;
        }


        if (mc.thePlayer.onGround && mc.thePlayer.isSprinting()) {
            this.shouldJump = true;
        }
    }

    @EventLink
    public void onPacketSend(ClientPacketEvent event) {
        if (mc.thePlayer == null) {
            return;
        }

        if (event.getPacket() instanceof C02PacketUseEntity
                && ((C02PacketUseEntity) event.getPacket()).getAction() == C02PacketUseEntity.Action.ATTACK) {
            this.lastAttackTick = mc.thePlayer.ticksExisted;
        }

        if (this.isCancellingAction && event.getPacket() instanceof C07PacketPlayerDigging) {
            event.setCancelled(true);
        }
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (this.shouldJump) {
            this.shouldJump = false;
            if (!mc.thePlayer.onGround) return;
            if (mc.gameSettings.keyBindJump.isKeyDown()) return;
            if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) return;
            if (Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled()) return;
            if (mc.theWorld.getBlockState(mc.thePlayer.getPosition()).getBlock() == Blocks.web) return;
            mc.thePlayer.jump();
        }
    }

    @Override
    public void onDisable() {
        this.reduceTicksCounter = -1;
        this.lastAttackTick = -1;
        this.shouldJump = false;
        this.isCancellingAction = false;
        this.pendingAttack = null;
        this.useItemTicks = 0;
    }
}