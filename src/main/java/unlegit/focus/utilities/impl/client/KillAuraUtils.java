package unlegit.focus.utilities.impl.client;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MathHelper;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.movement.NoSlowModule;
import unlegit.focus.modules.impl.player.AntiBotModule;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.player.InventoryUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Kill Aura was getting to long to the point
// I had to make a fucking util for it :sob:
public final class KillAuraUtils extends Utility {

    private static final long TICK_MS = 50L;

    private KillAuraUtils() {
    }

    public static EntityLivingBase getTarget() {
        List<Entity> rawList = PlayerUtils.getNearestTargetList(KillAuraModule.searchDistance.getValue().floatValue());
        List<EntityLivingBase> candidates = KillAuraModule.targetList;
        candidates.clear();

        for (Entity entity : rawList) {
            if (!(entity instanceof EntityLivingBase living)) continue;
            if (AntiBotModule.isBot(living)) continue;
            if (!isSelectedTarget(living)) continue;
            if (!KillAuraModule.throughWalls.getValue() && !PlayerUtils.canSeeEntity(living)) continue;

            candidates.add(living);
        }

        if (candidates.isEmpty()) {
            KillAuraModule.targetIndex = 0;
            return null;
        }

        if (KillAuraModule.mode.getValue() == KillAuraModule.Mode.SWITCH) {
            candidates.sort(Comparator.comparingInt(Entity::getEntityId));

            if (KillAuraModule.targetIndex >= candidates.size()) {
                KillAuraModule.targetIndex = 0;
            }

            EntityLivingBase current = KillAuraModule.target;
            int currentIndex = current == null ? -1 : candidates.indexOf(current);

            if (currentIndex != -1) {
                KillAuraModule.targetIndex = currentIndex;
            }

            if (current == null || currentIndex == -1) {
                KillAuraModule.switchTimer.reset();
            } else if (candidates.size() > 1 && KillAuraModule.switchTimer.hasTimeElapsed(KillAuraModule.switchSpeed.getValue() * 50.0, true)) {
                KillAuraModule.targetIndex = (KillAuraModule.targetIndex + 1) % candidates.size();
            }

            return candidates.get(KillAuraModule.targetIndex);
        }

        if (KillAuraModule.mode.getValue() == KillAuraModule.Mode.MULTI) {
            List<EntityLivingBase> attackable = new ArrayList<>(candidates);

            attackable.sort(Comparator.comparingDouble(EntityLivingBase::getHealth));
            EntityLivingBase best = attackable.stream().limit(3).min(Comparator.comparingDouble(living -> {
                float[] rot = RotationUtils.getRotationsToEntity(living);
                return Math.abs(MathUtils.getAngleDifference(mc.thePlayer.rotationYaw, rot[0]));
            })).orElse(attackable.getFirst());

            KillAuraModule.targetIndex = candidates.indexOf(best);
            return best;
        }

        EntityLivingBase bestEntity = null;
        double bestMetric = Double.MAX_VALUE;
        float bestAngle = Float.MAX_VALUE;
        int bestHurtTime = -1;

        for (EntityLivingBase living : candidates) {
            switch (KillAuraModule.targetPriority.getValue()) {
                case HEALTH:
                    if (living.getHealth() < bestMetric) {
                        bestMetric = living.getHealth();
                        bestEntity = living;
                    }
                    break;
                case ANGLE:
                    float[] rot = RotationUtils.getRotationsToEntity(living);
                    float diff = Math.abs(MathUtils.getAngleDifference(mc.thePlayer.rotationYaw, rot[0]));
                    if (diff < bestAngle) {
                        bestAngle = diff;
                        bestEntity = living;
                    }
                    break;
                case HURT_TIME:
                    if (living.hurtTime > bestHurtTime || (living.hurtTime == bestHurtTime && mc.thePlayer.getDistanceToEntity(living) < bestMetric)) {
                        bestHurtTime = living.hurtTime;
                        bestMetric = mc.thePlayer.getDistanceToEntity(living);
                        bestEntity = living;
                    }
                    break;
                case DISTANCE:
                default:
                    double dist = mc.thePlayer.getDistanceToEntity(living);
                    if (dist < bestMetric) {
                        bestMetric = dist;
                        bestEntity = living;
                    }
                    break;
            }
        }

        KillAuraModule.targetIndex = bestEntity == null ? 0 : candidates.indexOf(bestEntity);
        return bestEntity;
    }

    private static boolean isSelectedTarget(EntityLivingBase living) {
        boolean isPlayer = living instanceof EntityPlayer;
        boolean isInvisible = living.isInvisible();
        boolean isHostile = living instanceof IMob;
        boolean isAnimal = living instanceof EntityAnimal;
        boolean isFriend = PlayerUtils.isFriend(living);
        boolean isTeammate = PlayerUtils.isTeammate(living);
        boolean hasNoArmor = isPlayer && PlayerUtils.hasNoArmor((EntityPlayer) living);

        if (isFriend) {
            return false;
        }

        if (isTeammate && !KillAuraModule.targets.isSelected(KillAuraModule.Targets.TEAMMATES)) return false;
        if (isInvisible && !KillAuraModule.targets.isSelected(KillAuraModule.Targets.INVISIBLES)) return false;

        if (KillAuraModule.targets.isSelected(KillAuraModule.Targets.NO_ARMOR_ONLY)) {
            return hasNoArmor;
        }

        if (isPlayer) {
            return isTeammate || KillAuraModule.targets.isSelected(KillAuraModule.Targets.PLAYERS);
        }

        if (isHostile) {
            return KillAuraModule.targets.isSelected(KillAuraModule.Targets.HOSTILES);
        }

        if (isAnimal) {
            return KillAuraModule.targets.isSelected(KillAuraModule.Targets.ANIMALS);
        }

        return false;
    }

    public static double getCPS() {
        double minVal = KillAuraModule.minCps.getValue();
        double maxVal = KillAuraModule.maxCps.getValue();
        if (maxVal <= 0) maxVal = 1.0;
        if (minVal < 0) minVal = 0.0;
        if (minVal > maxVal) {
            double t = minVal;
            minVal = maxVal;
            maxVal = t;
        }

        SecureRandom random = new SecureRandom();
        double cps = minVal;

        switch (KillAuraModule.cpsRandomization.getValue()) {
            case BASIC_RANDOM:
                cps = minVal + ((maxVal - minVal) * random.nextDouble());
                break;
            case GAUSSIAN:
                double mean = (minVal + maxVal) / 2.0;
                double deviation = (maxVal - minVal) / 4.0;
                cps = mean + (random.nextGaussian() * deviation);
                break;
            case ADVANCED_RANDOM:
                double time = System.currentTimeMillis() / 250.0;
                double wave = (Math.sin(time) + 1.0) / 2.0;
                double noise = random.nextDouble() * 0.2 - 0.1;
                cps = minVal + ((maxVal - minVal) * MathHelper.clamp_double(wave + noise, 0.0, 1.0));
                break;
            case CHAOS: {
                double chaotic = Math.clamp((System.nanoTime() & 0xFFFFL) / 65536.0, 0.001, 0.999);
                int iterations = 3 + random.nextInt(12);
                for (int i = 0; i < iterations; i++) {
                    chaotic = 3.99 * chaotic * (1.0 - chaotic);
                }

                double norm = switch (random.nextInt(9)) {
                    case 0 -> random.nextDouble();
                    case 1 -> 0.5 + random.nextGaussian() * 0.35;
                    case 2 -> -Math.log(1.0 - random.nextDouble()) * 0.35;
                    case 3 -> Math.pow(Math.sin(random.nextDouble() * Math.PI / 2.0), 2.0);
                    case 4 -> 0.5 + 0.35 * Math.tan(Math.PI * (random.nextDouble() - 0.5));
                    case 5 -> chaotic;
                    case 6 -> random.nextBoolean() ? random.nextDouble() * 0.08 : 1.0 - random.nextDouble() * 0.08;
                    case 7 -> 0.5 + 0.5 * Math.sin(System.nanoTime() / (5.0E7 + random.nextDouble() * 4.0E8));
                    default -> Math.pow(random.nextDouble(), 0.25 + random.nextDouble() * 3.75);
                };

                norm += (chaotic - 0.5) * random.nextDouble() * 0.5;

                double roll = random.nextDouble();
                if (roll < 0.05) {
                    norm = random.nextDouble() * 0.03;
                } else if (roll < 0.10) {
                    norm = 1.0 - random.nextDouble() * 0.03;
                }

                norm = 1.0 - Math.abs(((norm % 2.0) + 2.0) % 2.0 - 1.0);
                cps = minVal + ((maxVal - minVal) * norm);
                break;
            }
        }

        return Math.max(1.0, MathHelper.clamp_double(cps, minVal, maxVal));
    }

    public static long computeNextDelay(boolean initial, long currentDelay) {
        double baseDelay = 1000.0 / getCPS();
        if (!initial && KillAuraModule.autoBlock.getValue() == KillAuraModule.AutoBlock.LEGIT && InventoryUtils.isHoldingSword()) {
            double cycleMs = NoSlowModule.isLegitReleaseActive() ? NoSlowModule.getLegitReleaseCycleMs() : baseDelay;
            double compensated = Math.max(cycleMs, baseDelay - cycleMs);
            return (long) compensated;
        }
        return (long) Math.max(25.0, baseDelay);
    }

    public static boolean isAttackReady(long nextAttackTime) {
        return System.currentTimeMillis() >= nextAttackTime;
    }

    private static long hitTimerDone(long nextAttackTime, long currentDelay) {
        long now = System.currentTimeMillis();
        if (now < nextAttackTime) return -1L;

        long base = now - nextAttackTime > TICK_MS ? now : nextAttackTime;
        long delay = computeNextDelay(false, currentDelay);
        return base + delay;
    }

    public static boolean hitTimerDone() {
        long next = KillAuraUtils.hitTimerDone(KillAuraModule.nextAttackTime, KillAuraModule.delay);
        if (next < 0) return false;

        KillAuraModule.nextAttackTime = next;
        KillAuraModule.delay = KillAuraUtils.computeNextDelay(false, KillAuraModule.delay);
        return true;
    }

    public static void restoreAttackKey() {
        KillAuraModule.heldClickTicks = 0;
        if (!KillAuraModule.attackKeyHeldByModule) return;
        KillAuraModule.attackKeyHeldByModule = false;
        if (mc != null && mc.gameSettings != null && mc.gameSettings.keyBindAttack != null) {
            int keyCode = mc.gameSettings.keyBindAttack.getKeyCode();
            boolean pressed = keyCode < 0
                    ? (keyCode + 100 >= 0 && keyCode + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(keyCode + 100))
                    : keyCode > 0 && Keyboard.isKeyDown(keyCode);
            mc.gameSettings.keyBindAttack.setPressed(pressed);
        }
    }

    public static void click() {
        KeyBinding attackKey = mc.gameSettings.keyBindAttack;
        int keyCode = attackKey.getKeyCode();
        mc.setLeftClickCounter(0);
        attackKey.setPressed(false);
        KeyBinding.onTick(keyCode);
        attackKey.setPressed(true);
        KillAuraModule.attackKeyHeldByModule = true;
        KillAuraModule.heldClickTicks = 1;
    }

    public static int findOtherSword() {
        int current = mc.thePlayer.inventory.currentItem;
        int best = -1;
        float bestDamage = -1.0f;

        for (int i = 0; i < 9; i++) {
            if (i == current) continue;
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemSword sword)) continue;

            float damage = sword.getDamageVsEntity();
            if (damage > bestDamage) {
                bestDamage = damage;
                best = i;
            }
        }

        return best;
    }
}