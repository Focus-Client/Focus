package unlegit.focus.modules.impl.combat;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.*;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.BadPacketsComponent;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.*;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.NoSlowModule;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.KillAuraUtils;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.InventoryUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// so this was like, horribly written and I had to completely re-structure and
// organize it. sorry for whoever read this code before this.
public class KillAuraModule extends Module {

    public KillAuraModule() {
        super("Kill Aura", "Automatically searches and attacks targets near you", ModuleCategory.COMBAT);
    }

    public static final SectionSetting targetingSection = section("Targeting");
    public static final MultiModeSetting<Targets> targets = targetingSection.multimode("Targets", Targets.PLAYERS, Targets.HOSTILES, Targets.TEAMMATES, Targets.INVISIBLES);
    public static final ModeSetting<TargetPriority> targetPriority = targetingSection.mode("Target Priority", TargetPriority.DISTANCE);
    public static final NumberSetting searchDistance = targetingSection.number("Search Distance", 6.0, 3, 12, 0.1);
    public static final BoolSetting throughWalls = targetingSection.bool("Through Walls", false);

    public static final SectionSetting attackingSection = section("Attacking");
    public static final ModeSetting<AttackTiming> attackTiming = attackingSection.mode("Attack Timing", AttackTiming.NORMAL);
    public static final ModeSetting<Mode> mode = attackingSection.mode("Mode", Mode.SINGLE);
    public static final ModeSetting<CpsRandomization> cpsRandomization = attackingSection.mode("CPS Randomization", CpsRandomization.GAUSSIAN);
    public static final NumberSetting minCps = attackingSection.number("Min CPS", 9.0, 1, 40.0, 1.0);
    public static final NumberSetting maxCps = attackingSection.number("Max CPS", 13.0, 1, 40.0, 1.0);
    public static final ModeSetting<AutoBlock> autoBlock = attackingSection.mode("Auto Block", AutoBlock.FAKE);
    public static final BoolSetting visualAutoBlock = attackingSection.bool("Visual Auto Block", true, () -> autoBlock.getValue() != AutoBlock.NONE);
    public static final NumberSetting switchSpeed = attackingSection.number("Switch Speed", 0.0, 0.0, 10.0, 1.0, () -> mode.getValue() == Mode.SWITCH);
    // I should specify that fullyLegitAttacking is real mouse clicks and restricts actual
    // hit registering to 3.0, but I don't know how I'd do that without an annoying notification.
    public static final BoolSetting fullyLegitAttacking = attackingSection.bool("Fully Legit Attacking", true);
    public static final NumberSetting attackDistance = attackingSection.number("Attack Distance", 3.0, 3, 6, 0.1, () -> !((fullyLegitAttacking.getValue() && autoBlock.getValue() != AutoBlock.DUAL_SWORD) || autoBlock.getValue() == AutoBlock.LEGIT));
    public static final NumberSetting swingDistance = attackingSection.number("Swing Distance", 6.0, 3, 6, 0.1);
    public static final NumberSetting blockDistance = attackingSection.number("Block Distance", 6.0, 3, 6, 0.1);
    public static final BoolSetting rayCastCheck = attackingSection.bool("Ray Cast Check", false, () -> mode.getValue() != Mode.MULTI && !((fullyLegitAttacking.getValue() && autoBlock.getValue() != AutoBlock.DUAL_SWORD) || autoBlock.getValue() == AutoBlock.LEGIT));
    public static final BoolSetting dontWorkWhenScaffolding = attackingSection.bool("Don't Work When Scaffolding", true);

    public static final SectionSetting rotationSection = section("Rotations");
    public static final ModeSetting<Rotations> rotations = rotationSection.mode("Rotations", Rotations.NORMAL);
    public static final ModeSetting<HitPoint> hitPoint = rotationSection.mode("Hit Point", HitPoint.CLOSEST, () -> RotationUtils.isRotationMode(Rotations.NORMAL) || RotationUtils.isRotationMode(Rotations.RAY_CASTED));
    public static final NumberSetting reflectionSamples = rotationSection.number("Reflection Samples", 12, 4, 32, 1, () -> RotationUtils.isRotationMode(Rotations.REFLECTION));
    public static final NumberSetting reflectionLookahead = rotationSection.number("Reflection Lookahead", 2, 0, 5, 1, () -> RotationUtils.isRotationMode(Rotations.REFLECTION));
    public static final BoolSetting reflectionNonPersistent = rotationSection.bool("Non Persistent", false, () -> RotationUtils.isRotationMode(Rotations.REFLECTION));
    public static final NumberSetting minRotationSpeed = rotationSection.number("Min Rotation Speed", 3, 0.1, 10, 0.1f, RotationUtils::usesRotationSpeed);
    public static final NumberSetting maxRotationSpeed = rotationSection.number("Max Rotation Speed", 7, 0.1, 10, 0.1f, RotationUtils::usesRotationSpeed);
    public static final ModeSetting<RotationComponent.MoveFix> moveFix = rotationSection.mode("Move Fix", RotationComponent.MoveFix.SILENT);

    public static final SectionSetting strafeSection = section("Target Strafe");
    public static final BoolSetting targetStrafe = strafeSection.bool("Target Strafe", false, () -> moveFix.getValue() == RotationComponent.MoveFix.OFF);
    public static final BoolSetting strict = strafeSection.bool("Strict", false, () -> moveFix.getValue() == RotationComponent.MoveFix.OFF && targetStrafe.getValue());
    public static final BoolSetting onlyOnSpace = strafeSection.bool("Only on Space", true, () -> moveFix.getValue() == RotationComponent.MoveFix.OFF && targetStrafe.getValue());
    public static final NumberSetting strafeRange = strafeSection.number("Strafe Range", 1, 0.2, 6, 0.1, () -> moveFix.getValue() == RotationComponent.MoveFix.OFF && targetStrafe.getValue());
    public static final NumberSetting strafeAngle = strafeSection.number("Angle", 20.0, 10.0, 90.0, 5.0, () -> moveFix.getValue() == RotationComponent.MoveFix.OFF && targetStrafe.getValue() && !strict.getValue());

    public static final BoolSetting autoDisable = bool("Auto Disable", true);

    public static EntityLivingBase target;
    public static boolean visualBlocking = false;
    public static boolean autoBlocking = false;
    public static boolean canAttack = true;
    public static boolean rotationOverride = false;
    public static boolean externalControl = false;
    public static boolean attackKeyHeldByModule = false;

    private EntityLivingBase lastTarget = null;
    public static TimerUtils switchTimer = new TimerUtils();
    public static List<EntityLivingBase> targetList = new ArrayList<>();
    public static int targetIndex = 0;

    public static long delay = 0;
    public static long nextAttackTime = 0;
    public static int heldClickTicks = 0;

    private int serverSlot = -1;
    private int lastClientSlot = -1;

    private float yaw;
    private boolean left;
    private boolean colliding;
    private boolean movementYawActive;

    public enum Mode {
        SWITCH("Switch"),
        SINGLE("Single"),
        MULTI("Multi");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum AttackTiming {
        NORMAL("Normal"),
        OLD_ANTICHEATS("Old Anticheats");

        public final String name;

        AttackTiming(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum Targets {
        PLAYERS("Players"),
        TEAMMATES("Teammates"),
        INVISIBLES("Invisibles"),
        HOSTILES("Hostiles"),
        ANIMALS("Animals"),
        NO_ARMOR_ONLY("No Armor Only");

        public final String name;

        Targets(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum TargetPriority {
        DISTANCE("Distance"),
        HEALTH("Health"),
        ANGLE("Angle"),
        HURT_TIME("Hurt Time");

        public final String name;

        TargetPriority(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum CpsRandomization {
        BASIC_RANDOM("Basic Random"),
        GAUSSIAN("Gaussian"),
        ADVANCED_RANDOM("Advanced Random"),
        CHAOS("Chaos");

        public final String name;

        CpsRandomization(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum Rotations {
        NORMAL("Normal"),
        HVH("HVH"),
        REFLECTION("Reflection"),
        RAY_CASTED("Ray Casted"),
        MIMIC("Mimic"),
        NONE("None");

        public final String name;

        Rotations(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum HitPoint {
        CLOSEST("Closest"),
        HEAD("Head"),
        CHEST("Chest"),
        BODY("Body"),
        FEET("Feet"),
        RANDOMIZED("Randomized");

        public final String name;

        HitPoint(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public enum AutoBlock {
        FAKE("Fake"),
        FULL("Full"),
        NCP("NCP"),
        LEGIT("Legit"),
        DUAL_SWORD("Dual Sword"),
        NONE("None");

        public final String name;

        AutoBlock(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc == null || mc.gameSettings == null || mc.gameSettings.keyBindAttack == null) return;
        // click tick update
        if (heldClickTicks > 0) {
            heldClickTicks--;
            if (heldClickTicks == 0) {
                KillAuraUtils.restoreAttackKey();
            }
        }

        // fuck .equals it was making fucking null pointers
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        if (!cantContinue()) return;

        EntityLivingBase newTarget = KillAuraUtils.getTarget();
        if (newTarget != lastTarget) {
            lastTarget = newTarget;
            RotationUtils.resetHold();
        }
        target = newTarget;

        // cant use resetCombat because that would reset the rotations and shit
        if (target == null) {
            unblock();
            KillAuraUtils.restoreAttackKey();
            canAttack = true;
            visualBlocking = false;
            movementYawActive = false;
            lastTarget = null;
            RotationUtils.resetHold();
            return;
        }

        rotations();
        if (attackTiming.getValue() == AttackTiming.NORMAL) {
            if (autoBlock.getValue() == AutoBlock.LEGIT || autoBlock.getValue() == AutoBlock.DUAL_SWORD) {
                autoBlock();
            } else {
                attack();
                autoBlock();
            }
        }
        targetStrafe();
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        if (target == null) return;

        // POST MOTION BYPASS!!1!1 🤑🤑🤑

        if (attackTiming.getValue() == AttackTiming.OLD_ANTICHEATS) {
            if (autoBlock.getValue() == AutoBlock.LEGIT || autoBlock.getValue() == AutoBlock.DUAL_SWORD) {
                autoBlock();
            } else {
                attack();
                autoBlock();
            }
        }

        if (externalControl || autoBlock.getValue() != AutoBlock.NCP) return;

        if (!autoBlocking && InventoryUtils.isHoldingSword() && mc.thePlayer.getDistanceToEntity(target) <= blockDistance.getValue().floatValue()) {
            PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(mc.thePlayer.getHeldItem()));
            autoBlocking = true;
        }
    }

    @EventLink
    public void onJump(JumpEvent event) {
        if (target == null || !movementYawActive) return;
        event.setYaw(yaw);
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (target == null || !movementYawActive) return;
        event.setYaw(yaw);
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        visualBlocking = false;
        resetCombatState();
        if (!autoDisable.getValue()) return;
        NotificationComponent.pop(getLabel(), "World change detected, disabled Kill Aura!");
        this.setEnabled(false);
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null || !autoDisable.getValue()) return;
        if (!(event.getPacket() instanceof S08PacketPlayerPosLook packet)) return;

        Set<S08PacketPlayerPosLook.EnumFlags> flags = packet.func_179834_f();
        double x = packet.getX() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.X) ? mc.thePlayer.posX : 0.0);
        double y = packet.getY() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Y) ? mc.thePlayer.posY : 0.0);
        double z = packet.getZ() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Z) ? mc.thePlayer.posZ : 0.0);
        if (PlayerUtils.isAwayFromPos(x, y, z, 25.0) && (mc.thePlayer.getHeldItem() == null || !(mc.thePlayer.getHeldItem().getItem() instanceof ItemEnderPearl))) {
            NotificationComponent.pop(getLabel(), "Teleport detected, disabled Kill Aura!");
            setEnabled(false);
        }
    }

    private boolean cantContinue() {
        boolean scaffolding = dontWorkWhenScaffolding.getValue() && Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled();
        setCancelled(scaffolding);

        boolean eating = mc.thePlayer != null
                && mc.thePlayer.isUsingItem()
                && mc.thePlayer.getItemInUse() != null
                && mc.thePlayer.getItemInUse().getItem() instanceof ItemFood;

        if (mc.thePlayer == null || mc.theWorld == null || scaffolding || eating) {
            if (target != null || autoBlocking || heldClickTicks > 0) {
                visualBlocking = false;
                resetCombatState();
            } else {
                targetList.clear();
            }
            return false;
        }

        return true;
    }

    private void rotations() {
        if (mc.thePlayer == null || target == null || rotations.getValue() == Rotations.NONE) return;
        if (rotationOverride) return;

        float[] rotation = switch (rotations.getValue()) {
            case NORMAL -> RotationUtils.getRotationsToVector(RotationUtils.resolveHitVec(target));
            case HVH -> RotationUtils.getHvhRotations(target, 1.0f);
            case REFLECTION -> reflectionNonPersistent.getValue()
                    ? RotationUtils.holdRotation(() -> RotationUtils.reflectionRotation(target), target, swingDistance.getValue())
                    : RotationUtils.reflectionRotation(target);
            case RAY_CASTED ->
                    RotationUtils.holdRotation(() -> RotationUtils.getRotationsToVector(RotationUtils.resolveHitVec(target)), target, swingDistance.getValue());
            case MIMIC -> RotationUtils.mimicRotation(target);
            case NONE -> null;
        };

        if (rotation == null) return;

        float rotSpeed = RotationUtils.isRotationMode(Rotations.HVH) || RotationUtils.isRotationMode(Rotations.MIMIC)
                ? RotationUtils.FIXED_SPEED
                : (float) MathUtils.getRandom(minRotationSpeed.getValue(), maxRotationSpeed.getValue());

        RotationComponent.setRotations(rotation, rotSpeed, RotationUtils.activeMoveFix());
    }

    private void autoBlock() {
        if (mc.thePlayer == null || mc.theWorld == null || target == null || mc.playerController == null) return;

        if (visualAutoBlock.getValue() && autoBlock.getValue() != AutoBlock.NONE && (InventoryUtils.isHoldingSword() || externalControl)) {
            visualBlocking = true;
        } else {
            visualBlocking = autoBlocking;
        }

        if (externalControl) {
            KillAuraUtils.restoreAttackKey();
            return;
        }

        if (autoBlock.getValue() != AutoBlock.LEGIT && autoBlock.getValue() != AutoBlock.DUAL_SWORD) {
            if (!shouldBlock()) return;
        }

        switch (autoBlock.getValue()) {
            case LEGIT:
                boolean block = shouldBlock() && (mc.thePlayer.hurtTime <= 0 || mc.thePlayer.hurtTime >= 9) && (NoSlowModule.isLegitReleaseActive() || !KillAuraUtils.isAttackReady(nextAttackTime));

                if (autoBlocking && !block) {
                    boolean canRelease = !BadPacketsComponent.isAttack() && !BadPacketsComponent.isUse() && !BadPacketsComponent.isRelease();
                    if (!canRelease) return;

                    mc.gameSettings.keyBindUseItem.setPressed(false);
                    autoBlocking = false;
                    canAttack = true;

                    if (mc.thePlayer.isUsingItem()) {
                        mc.playerController.onStoppedUsingItem(mc.thePlayer);
                    }

                    KillAuraUtils.restoreAttackKey();
                    return;
                }

                mc.gameSettings.keyBindUseItem.setPressed(block);
                autoBlocking = block;

                if (attackKeyHeldByModule) {
                    KillAuraUtils.restoreAttackKey();
                }

                attack();
                break;
            case DUAL_SWORD:
                // this was skidded from Raven B4 but 🤑🤑🤑🤑🤑
                int current = mc.thePlayer.inventory.currentItem;
                if (serverSlot == -1 || current != lastClientSlot) {
                    serverSlot = current;
                }
                lastClientSlot = current;

                int other = KillAuraUtils.findOtherSword();

                if (!shouldBlock() || other == -1) {
                    if (autoBlocking) {
                        unblock();
                        return;
                    }
                    canAttack = true;
                    attack();
                    return;
                }

                ItemStack held = mc.thePlayer.getHeldItem();
                boolean rotationHits = RotationUtils.hitsTarget(RotationComponent.rotations, target, attackDistance.getValue().floatValue() + 0.3f);

                if (!KillAuraUtils.isAttackReady(nextAttackTime) || !rotationHits) {
                    if (!autoBlocking) {
                        PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(held));
                        mc.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
                        autoBlocking = true;
                        canAttack = true;
                    }
                    return;
                }

                if (BadPacketsComponent.isRelease() || hasConflictingAction()) {
                    return;
                }

                int slot = serverSlot == current ? other : current;
                PacketUtils.sendPacket(new C09PacketHeldItemChange(slot));
                serverSlot = slot;

                if (attack()) {
                    MovingObjectPosition hit = RayCastUtils.rayCast(RotationComponent.rotations, attackDistance.getValue().floatValue() + 0.3f);
                    if (hit == null || hit.entityHit != target) {
                        return;
                    }
                    Vec3 offset = new Vec3(hit.hitVec.xCoord - target.posX, hit.hitVec.yCoord - target.posY, hit.hitVec.zCoord - target.posZ);
                    PacketUtils.sendPacket(new C02PacketUseEntity(target, offset));
                    PacketUtils.sendPacket(new C02PacketUseEntity(target, C02PacketUseEntity.Action.INTERACT));

                    PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(held));
                    mc.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
                    autoBlocking = true;
                    canAttack = true;
                }
                break;
            case FULL:
                // ideally I don't want this to flag PacketOrders on Grim,
                // but it wouldn't be full if I made it not.
                ItemStack fullHeld = mc.thePlayer.getHeldItem();
                canAttack = true;
                PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(fullHeld));
                mc.thePlayer.setItemInUse(fullHeld, fullHeld.getMaxItemUseDuration());
                autoBlocking = true;
                break;
            default:
                break;
        }
    }

    private boolean unblock() {
        if (!autoBlocking) {
            canAttack = true;
            return false;
        }

        if (autoBlock.getValue() == AutoBlock.FAKE) {
            autoBlocking = false;
            canAttack = true;
            return false;
        }

        if (autoBlock.getValue() == AutoBlock.DUAL_SWORD) {
            if (hasConflictingAction()) {
                return true;
            }

            int current = mc.thePlayer.inventory.currentItem;

            if (serverSlot != -1 && serverSlot != current) {
                PacketUtils.sendPacket(new C09PacketHeldItemChange(current));
            } else if (InventoryUtils.isHoldingSword()) {
                PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
            }

            mc.thePlayer.clearItemInUse();
            serverSlot = current;
            mc.gameSettings.keyBindUseItem.setPressed(false);
            autoBlocking = false;
            canAttack = true;
            return true;
        }

        if (autoBlock.getValue() == AutoBlock.LEGIT) {
            boolean canRelease = !BadPacketsComponent.isAttack() && !BadPacketsComponent.isUse() && !BadPacketsComponent.isRelease();
            if (!canRelease) {
                return true;
            }

            mc.gameSettings.keyBindUseItem.setPressed(false);
            autoBlocking = false;
            canAttack = true;

            if (mc.playerController != null && mc.thePlayer.isUsingItem()) {
                mc.playerController.onStoppedUsingItem(mc.thePlayer);
            }

            return true;
        }

        mc.gameSettings.keyBindUseItem.setPressed(false);

        if (InventoryUtils.isHoldingSword()) {
            PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
            if (autoBlock.getValue() == AutoBlock.FULL) {
                mc.thePlayer.clearItemInUse();
            }
        }

        autoBlocking = false;
        canAttack = true;
        return true;
    }

    private boolean hasConflictingAction() {
        return BadPacketsComponent.isAttack()
                || BadPacketsComponent.isSwing()
                || BadPacketsComponent.isUse()
                || BadPacketsComponent.isRelease()
                || BadPacketsComponent.isSlot()
                || BadPacketsComponent.isBlock();
    }

    private boolean shouldBlock() {
        return target != null
                && autoBlock.getValue() != AutoBlock.NONE
                && autoBlock.getValue() != AutoBlock.NCP
                && mc.thePlayer != null
                && InventoryUtils.isHoldingSword()
                && mc.thePlayer.getDistanceToEntity(target) <= blockDistance.getValue().floatValue();
    }

    private boolean attack() {
        if (mc.thePlayer == null || mc.theWorld == null || target == null) return false;

        if (visualAutoBlock.getValue() && autoBlock.getValue() != AutoBlock.NONE && (InventoryUtils.isHoldingSword() || externalControl)) {
            visualBlocking = true;
        } else {
            visualBlocking = autoBlocking;
        }

        if (externalControl) {
            KillAuraUtils.restoreAttackKey();
            return false;
        }

        if (autoBlock.getValue() != AutoBlock.LEGIT && autoBlock.getValue() != AutoBlock.DUAL_SWORD) {
            if (autoBlocking && autoBlock.getValue() != AutoBlock.NCP && !shouldBlock()) {
                if (unblock()) {
                    KillAuraUtils.restoreAttackKey();
                    return false;
                }
            }
        }

        if (mc.playerController == null || !canAttack) {
            return false;
        }
        if (!KillAuraUtils.hitTimerDone()) return false;

        boolean legit = (fullyLegitAttacking.getValue() && autoBlock.getValue() != AutoBlock.DUAL_SWORD) || autoBlock.getValue() == AutoBlock.LEGIT;

        if (mode.getValue() == Mode.MULTI && !legit) {
            boolean swung = false;

            for (EntityLivingBase living : new ArrayList<>(targetList)) {
                if (living.isDead || living.getHealth() <= 0) continue;
                if (PlayerUtils.reachDistance(living) > attackDistance.getValue().floatValue()) continue;

                if (!swung) {
                    mc.thePlayer.swingItem();
                    swung = true;
                }

                mc.playerController.attackEntity(mc.thePlayer, living);
            }
            return true;
        }

        double dist = PlayerUtils.reachDistance(target);

        if (legit) {
            MovingObjectPosition ray = RayCastUtils.rayCast(RotationComponent.rotations, searchDistance.getValue().floatValue());
            if (ray == null || ray.entityHit != target) return false;
            if (dist <= swingDistance.getValue().floatValue()) {
                KillAuraUtils.click();
            }
            return false;
        }

        if (dist <= attackDistance.getValue().floatValue()) {
            if (BadPacketsComponent.isBlock() && autoBlock.getValue() == AutoBlock.LEGIT) return false;
            if (rayCastCheck.getValue()) {
                MovingObjectPosition ray = RayCastUtils.rayCast(RotationComponent.rotations, searchDistance.getValue().floatValue());
                if (ray == null || ray.entityHit != target) return false;
            }
            if (autoBlock.getValue() == AutoBlock.DUAL_SWORD && !RotationUtils.hitsTarget(RotationComponent.rotations, target, attackDistance.getValue().floatValue() + 0.3f)) {
                return false;
            }
            mc.thePlayer.swingItem();
            mc.playerController.attackEntity(mc.thePlayer, target);
            return true;
        }

        if (dist <= swingDistance.getValue().floatValue()) {
            KillAuraUtils.click();
        }
        return false;
    }

    private void targetStrafe() {
        if (mc.thePlayer == null || target == null) return;
        if (!targetStrafe.getValue() || moveFix.getValue() != RotationComponent.MoveFix.OFF) {
            movementYawActive = false;
            return;
        }

        movementYawActive = true;
        Module speed = Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class);
        Module flight = Focus.INSTANCE.getModuleManager().getModule(FlightModule.class);

        if (onlyOnSpace.getValue() && !mc.gameSettings.keyBindJump.isKeyDown() || !(mc.gameSettings.keyBindForward.isKeyDown() && (flight != null && flight.isEnabled() || speed != null && speed.isEnabled()))) {
            movementYawActive = false;
            return;
        }

        if (mc.thePlayer.isCollidedHorizontally || !PlayerUtils.isBlockUnder(5, false)) {
            if (!colliding) {
                MoveUtils.strafe();
                left = !left;
            }
            colliding = true;
        } else {
            colliding = false;
        }

        if (strict.getValue()) {
            float strafeYaw = RotationUtils.calculate(target).getX() + (90 + 45) * (left ? -1 : 1);

            final double range = this.strafeRange.getValue() + Math.random() / 100f;
            final double posX = -MathHelper.sin((float) Math.toRadians(strafeYaw)) * range + target.posX;
            final double posZ = MathHelper.cos((float) Math.toRadians(strafeYaw)) * range + target.posZ;

            this.yaw = RotationUtils.calculate(new Vector3d(posX, target.posY, posZ)).getX();
        } else {
            double deltaX = mc.thePlayer.posX - target.posX;
            double deltaZ = mc.thePlayer.posZ - target.posZ;
            double currentAngle = Math.atan2(deltaZ, deltaX);
            double step = Math.toRadians(strafeAngle.getValue()) * (left ? -1 : 1);
            double nextAngle = currentAngle + step;
            double radius = strafeRange.getValue();

            double posX = target.posX + Math.cos(nextAngle) * radius;
            double posZ = target.posZ + Math.sin(nextAngle) * radius;

            this.yaw = RotationUtils.calculate(new Vector3d(posX, target.posY, posZ)).getX();
        }

        mc.thePlayer.movementYaw = this.yaw;
    }

    private void resetCombatState() {
        if (autoBlocking) {
            unblock();
        } else if (mc != null && mc.gameSettings != null && mc.gameSettings.keyBindUseItem != null) {
            mc.gameSettings.keyBindUseItem.setPressed(false);
            canAttack = true;
        } else {
            canAttack = true;
        }
        KillAuraUtils.restoreAttackKey();
        autoBlocking = false;
        movementYawActive = false;
        nextAttackTime = 0;
        target = null;
        targetList.clear();
        delay = 0;
        lastTarget = null;
        RotationUtils.resetHold();
        targetIndex = 0;
        serverSlot = -1;
        lastClientSlot = -1;
        switchTimer.reset();
    }

    @Override
    public void onEnable() {
        resetCombatState();
        delay = KillAuraUtils.computeNextDelay(true, delay);
        super.onEnable();
    }

    @Override
    public void onDisable() {
        visualBlocking = false;
        resetCombatState();
        super.onDisable();
    }
}