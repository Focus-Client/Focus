package unlegit.focus.modules.impl.ghost;

import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.input.LeftClickEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.BacktrackModule;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;
import unlegit.focus.utilities.impl.player.SimulationUtils;

public class HitSelectModule extends Module {

    public HitSelectModule() {
        super("Hit Select", "Blocks clicks to hit at better times", ModuleCategory.GHOST);
    }

    public static final SectionSetting rangeSection = section("Range");
    public static final NumberSetting attackRange = rangeSection.number("Attack Range", 3.0, 3.0, 6.0, 0.1);
    public static final NumberSetting searchRange = rangeSection.number("Search Range", 3.5, 3.0, 6.0, 0.1);

    public static final SectionSetting predictionSection = section("Prediction");
    public static final NumberSetting selfPredictionTicks = predictionSection.number("Self Prediction Ticks", 2, 0, 10, 1);
    public static final NumberSetting targetPredictionTicks = predictionSection.number("Target Prediction Ticks", 2, 0, 10, 1);

    public static final SectionSetting hurtSection = section("Hurt Time");
    public static final BoolSetting baseHurtTimeOnPing = hurtSection.bool("Base hurtTime on ping", false);
    public static final NumberSetting validMinHurtTime = hurtSection.number("Min Hurt Time", 3, 0, 10, 1);
    public static final NumberSetting validMaxHurtTime = hurtSection.number("Max Hurt Time", 3, 0, 10, 1);
    public static final NumberSetting tradeTimeoutTicks = hurtSection.number("Trade Timeout Ticks", 5, 0, 10, 1);
    public static final NumberSetting midTradeMinHurtTime = hurtSection.number("Mid Trade Min Hurt Time", 2, -5, 10, 1);
    public static final NumberSetting midTradeMaxHurtTime = hurtSection.number("Mid Trade Max Hurt Time", 3, -5, 10, 1);

    public static final SectionSetting miscSection = section("Misc");
    public static final BoolSetting forceAttackOnBacktrack = miscSection.bool("Force attack on Backtrack", false);
    public static final BoolSetting counterHitSelect = miscSection.bool("Counter hit select", true);

    private static final double HIT_REACH = 3.0;

    private EntityLivingBase target;
    private boolean shouldClick = true;
    private final TimerUtils hurtTimer = new TimerUtils();
    private int extraHurtTime;
    private int lastTargetId = -1;
    private float lastDamage;
    private int calcHurtTime;

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        calcHurtTime = baseHurtTimeOnPing.getValue() ? pingTicks() : 0;

        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        if (aura != null && aura.isEnabled()) {
            target = KillAuraModule.target;
        }

        if (target != null && (!target.isEntityAlive() || target.getHealth() <= 0.0F
                || distanceToBox(mc.thePlayer.getPositionEyes(1.0F), target) > searchRange.getValue())) {
            target = null;
        }

        if (target != null) {
            if (target.getEntityId() != lastTargetId) {
                lastTargetId = target.getEntityId();
                extraHurtTime = 0;
                lastDamage = 0.0F;
                hurtTimer.reset();
            }

            if (target.hurtTime == 0) {
                extraHurtTime--;
            } else {
                extraHurtTime = target.hurtTime;
            }

            shouldClick = shouldClick();
        } else {
            lastTargetId = -1;
            shouldClick = true;
        }

        String suffix = String.valueOf(shouldClick);
        if (!suffix.equals(getSuffix())) {
            setSuffix(suffix);
        }
    }

    @EventLink
    public void onAttack(AttackEvent event) {
        EntityLivingBase attacked = event.target;
        if (attacked == null) {
            return;
        }

        if (attacked != target) {
            lastTargetId = attacked.getEntityId();
            extraHurtTime = 0;
            lastDamage = 0.0F;
            hurtTimer.reset();
        }

        target = attacked;
    }

    @EventLink
    public void onLeftClick(LeftClickEvent event) {
        if (mc.thePlayer == null || target == null) {
            return;
        }

        float damage = computeDamage(target);

        if (!shouldClick) {
            if (damage > lastDamage) {
                lastDamage = damage;
                setSuffix("true");
            } else {
                event.setCancelled(true);
            }
        } else {
            lastDamage = damage;
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    @Override
    public void onDisable() {
        reset();
        super.onDisable();
    }

    private void reset() {
        target = null;
        shouldClick = true;
        lastTargetId = -1;
        lastDamage = 0.0F;
        extraHurtTime = 0;
        hurtTimer.reset();
    }

    private boolean shouldClick() {
        EntityLivingBase current = target;

        SimulationUtils sim = SimulationUtils.fromClientPlayer(mc.thePlayer.movementInput);
        int simHurt = mc.thePlayer.hurtTime;
        boolean falling = mc.thePlayer.fallDistance > 0.0F;
        int selfTicks = selfPredictionTicks.getValue().intValue();

        SimulationUtils.enterSpeculativeMovement();
        try {
            for (int i = 0; i < selfTicks; i++) {
                sim.tick();

                if (i == 0 && sim.fallDistance > 0.0F) {
                    falling = true;
                }

                if (simHurt > 0) {
                    simHurt--;
                }
            }

            boolean targetHittable = current.hurtTime <= getOptimalHurtTime();
            boolean onGround = current instanceof EntityPlayer player
                    && player.posY - MoveUtils.findGround(player) < targetPredictionTicks.getValue();
            boolean selfHittable = hittableBy(current) && distanceToBox(current.getPositionEyes(1.0F), mc.thePlayer.getEntityBoundingBox()) < HIT_REACH && onGround;

            if (simHurt <= 0) {
                applyKnockback(sim, current);
            }

            if (counterHitSelect.getValue()) {
                if (!falling && selfTicks == 0) {
                    falling = predictFalling();
                }

                Vec3 velocity = RotationUtils.getVelocity(current);
                AxisAlignedBB predictedBox = box(current).offset(velocity.xCoord, velocity.yCoord, velocity.zCoord);
                double predictedSelfDist = distanceToBox(mc.thePlayer.getPositionEyes(1.0F), predictedBox);

                if (predictedSelfDist < attackRange.getValue()
                        && reach(current) > 1.0
                        && !current.isSwingInProgress
                        && isMovingTowards(current, mc.thePlayer)
                        && rotDiff(current) < 45.0F
                        && !falling
                        && onGround
                        && current.hurtTime == 0) {
                    return false;
                }
            }

            if (mc.thePlayer.hurtTime != 0) {
                hurtTimer.reset();
            }

            double reach = distanceToBox(mc.thePlayer.getPositionEyes(1.0F), current);
            boolean shouldMidTrade = !onGround
                    && reach < attackRange.getValue() - 0.4
                    && mc.thePlayer.getHealth() + mc.thePlayer.getAbsorptionAmount() >= current.getHealth() + current.getAbsorptionAmount()
                    && rayBoxDistance(sim.getPositionEyes(), mc.thePlayer.getLook(1.0F), box(current)) <= attackRange.getValue();

            boolean shouldReduce = !hurtTimer.hasTimeElapsed(tradeTimeoutTicks.getValue() * 50.0);

            if (shouldReduce && shouldMidTrade) {
                int ticksForGround = ticksToGround();
                double progress = ticksForGround / 5.0;
                int midTradeHurtTime = (int) (midTradeMinHurtTime.getValue() + (midTradeMaxHurtTime.getValue() - midTradeMinHurtTime.getValue()) * progress);
                int hurt = extraHurtTime - calcHurtTime;

                if (hurt > midTradeHurtTime && hurt <= validMaxHurtTime.getValue()) {
                    return false;
                }
            }

            boolean forceOnBacktrack = forceAttackOnBacktrack.getValue() && backtrackLagging();
            boolean targetOnFire = !current.isPotionActive(Potion.fireResistance) && current.isBurning();

            return targetHittable || shouldReduce || selfHittable || forceOnBacktrack || targetOnFire;
        } finally {
            SimulationUtils.leaveSpeculativeMovement();
        }
    }

    private double reach(EntityLivingBase current) {
        return distanceToBox(mc.thePlayer.getPositionEyes(1.0F), current);
    }

    private void applyKnockback(SimulationUtils sim, EntityLivingBase attacker) {
        int knockback = EnchantmentHelper.getKnockbackModifier(attacker);

        if (attacker.isSprinting()) {
            knockback++;
        }

        double yaw = Math.toRadians(attacker.rotationYawHead);
        sim.motionX += -Math.sin(yaw) * (float) knockback * 0.5F;
        sim.motionY += 0.1D;
        sim.motionZ += Math.cos(yaw) * (float) knockback * 0.5F;
    }

    private int ticksToGround() {
        SimulationUtils sim = SimulationUtils.fromClientPlayer(mc.thePlayer.movementInput);

        SimulationUtils.enterSpeculativeMovement();
        try {
            for (int i = 0; i < 5; i++) {
                sim.tick();

                if (sim.onGround) {
                    return i + 1;
                }
            }
        } finally {
            SimulationUtils.leaveSpeculativeMovement();
        }

        return 5;
    }

    private boolean predictFalling() {
        SimulationUtils sim = SimulationUtils.fromClientPlayer(mc.thePlayer.movementInput);

        SimulationUtils.enterSpeculativeMovement();
        try {
            sim.tick();
            return sim.fallDistance > 0.0F;
        } finally {
            SimulationUtils.leaveSpeculativeMovement();
        }
    }

    private int getOptimalHurtTime() {
        return validMinHurtTime.getValue().intValue() + calcHurtTime;
    }

    private int pingTicks() {
        if (mc.getNetHandler() == null) {
            return 0;
        }

        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        if (info == null) {
            return 0;
        }

        return MathHelper.clamp_int((int) Math.round(info.getResponseTime() / 50.0), 0, 20);
    }

    private boolean hittableBy(EntityLivingBase entity) {
        return distanceToBox(entity.getPositionEyes(1.0F), mc.thePlayer.getEntityBoundingBox()) < HIT_REACH;
    }

    private boolean backtrackLagging() {
        BacktrackModule backtrack = Focus.INSTANCE.getModuleManager().getModule(BacktrackModule.class);
        return backtrack != null && backtrack.isEnabled() && backtrack.isLagging();
    }

    private float computeDamage(EntityLivingBase current) {
        float damage = (float) mc.thePlayer.getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue();
        float enchant = EnchantmentHelper.getModifierForCreature(mc.thePlayer.getHeldItem(), current.getCreatureAttribute());
        boolean critical = mc.thePlayer.fallDistance > 0.0F
                && !mc.thePlayer.onGround
                && !mc.thePlayer.isOnLadder()
                && !mc.thePlayer.isInWater()
                && !mc.thePlayer.isPotionActive(Potion.blindness)
                && mc.thePlayer.ridingEntity == null;

        if (critical && damage > 0.0F) {
            damage *= 1.5F;
        }

        return damage + enchant;
    }

    private float rotDiff(EntityLivingBase current) {
        AxisAlignedBB playerBox = mc.thePlayer.getEntityBoundingBox();
        Vec3 center = new Vec3((playerBox.minX + playerBox.maxX) * 0.5, (playerBox.minY + playerBox.maxY) * 0.5, (playerBox.minZ + playerBox.maxZ) * 0.5);
        float[] rotations = RotationUtils.getRotationsToVector(center, current.getPositionEyes(1.0F));
        float yawDiff = Math.abs(MathHelper.wrapAngleTo180_float(rotations[0] - current.rotationYawHead));
        float pitchDiff = Math.abs(rotations[1] - current.rotationPitch);
        return (float) Math.hypot(yawDiff, pitchDiff);
    }

    private boolean isMovingTowards(EntityLivingBase source, EntityLivingBase to) {
        double mx = source.posX - source.lastTickPosX;
        double mz = source.posZ - source.lastTickPosZ;
        double movementLength = Math.sqrt(mx * mx + mz * mz);

        if (movementLength == 0.0) {
            return false;
        }

        double tx = to.posX - source.posX;
        double tz = to.posZ - source.posZ;
        double targetLength = Math.sqrt(tx * tx + tz * tz);

        if (targetLength == 0.0) {
            return false;
        }

        return (mx * tx + mz * tz) / (movementLength * targetLength) >= 0.5;
    }

    private AxisAlignedBB box(EntityLivingBase entity) {
        AxisAlignedBB boundingBox = entity.getEntityBoundingBox();
        HitboxExpandModule expand = Focus.INSTANCE.getModuleManager().getModule(HitboxExpandModule.class);

        if (expand != null && expand.isEnabled()) {
            double amount = HitboxExpandModule.amount.getValue();

            if (amount > 0.0) {
                return boundingBox.expand(amount, amount, amount);
            }
        }

        return boundingBox;
    }

    private double distanceToBox(Vec3 point, EntityLivingBase entity) {
        return distanceToBox(point, box(entity));
    }

    private double distanceToBox(Vec3 point, AxisAlignedBB boundingBox) {
        double dx = Math.max(Math.max(boundingBox.minX - point.xCoord, 0.0), point.xCoord - boundingBox.maxX);
        double dy = Math.max(Math.max(boundingBox.minY - point.yCoord, 0.0), point.yCoord - boundingBox.maxY);
        double dz = Math.max(Math.max(boundingBox.minZ - point.zCoord, 0.0), point.zCoord - boundingBox.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private double rayBoxDistance(Vec3 origin, Vec3 direction, AxisAlignedBB boundingBox) {
        double[] originValues = {origin.xCoord, origin.yCoord, origin.zCoord};
        double[] directionValues = {direction.xCoord, direction.yCoord, direction.zCoord};
        double[] minValues = {boundingBox.minX, boundingBox.minY, boundingBox.minZ};
        double[] maxValues = {boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ};

        double tMin = 0.0;
        double tMax = Double.MAX_VALUE;

        for (int i = 0; i < 3; i++) {
            double originValue = originValues[i];
            double directionValue = directionValues[i];

            if (Math.abs(directionValue) < 1.0E-7) {
                if (originValue < minValues[i] || originValue > maxValues[i]) {
                    return Double.MAX_VALUE;
                }
            } else {
                double t1 = (minValues[i] - originValue) / directionValue;
                double t2 = (maxValues[i] - originValue) / directionValue;

                if (t1 > t2) {
                    double swap = t1;
                    t1 = t2;
                    t2 = swap;
                }

                if (t1 > tMin) {
                    tMin = t1;
                }

                if (t2 < tMax) {
                    tMax = t2;
                }

                if (tMin > tMax) {
                    return Double.MAX_VALUE;
                }
            }
        }

        return tMin;
    }
}
