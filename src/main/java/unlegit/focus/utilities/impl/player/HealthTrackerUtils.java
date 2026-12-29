package unlegit.focus.utilities.impl.player;

import com.google.common.collect.Multimap;
import net.minecraft.entity.DataWatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import unlegit.focus.utilities.Utility;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class HealthTrackerUtils extends Utility {

    private static final int HEALTH_DATA_ID = 6;
    private static final int MAX_MISMATCHES = 2;
    private static final float MATCH_EPSILON = 0.02F;
    private static final long PENDING_TIMEOUT = 1000L;
    private static final long HURT_WINDOW = 500L;

    private static final Map<Integer, Tracker> TRACKERS = new HashMap<>();
    private static int serverSlot = -1;

    private HealthTrackerUtils() {
    }

    public static float getHealth(EntityLivingBase entity) {
        if (entity == null) {
            return 0.0F;
        }

        if (mc.thePlayer == null || mc.theWorld == null || entity == mc.thePlayer) {
            return entity.getHealth();
        }

        if (entity.getHealth() <= 0.0F) {
            return 0.0F;
        }

        Tracker tracker = getOrCreate(entity);
        return Math.max(0.0F, Math.min(tracker.health, tracker.maxHealth));
    }

    public static float getMaxHealth(EntityLivingBase entity) {
        if (entity == null) {
            return 1.0F;
        }

        if (mc.thePlayer == null || mc.theWorld == null || entity == mc.thePlayer) {
            return Math.max(1.0F, entity.getMaxHealth());
        }

        return getOrCreate(entity).maxHealth;
    }

    public static void onClientPacket(Packet<?> packet) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (packet instanceof C09PacketHeldItemChange change) {
            int slot = change.getSlotId();
            serverSlot = slot >= 0 && slot < 9 ? slot : -1;
            return;
        }

        if (packet instanceof C02PacketUseEntity use && use.getAction() == C02PacketUseEntity.Action.ATTACK) {
            Entity entity = use.getEntityFromWorld(mc.theWorld);

            if (entity instanceof EntityLivingBase living && living != mc.thePlayer) {
                onAttack(living);
            }
        }
    }

    public static void onServerPacket(Packet<?> packet) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (packet instanceof S1CPacketEntityMetadata metadata) {
            Entity entity = mc.theWorld.getEntityByID(metadata.getEntityId());

            if (!(entity instanceof EntityLivingBase living) || living == mc.thePlayer) {
                return;
            }

            List<DataWatcher.WatchableObject> values = metadata.func_149376_c();

            if (values == null) {
                return;
            }

            for (DataWatcher.WatchableObject value : values) {
                if (value.getObjectType() != 3 || value.getDataValueId() != HEALTH_DATA_ID) {
                    continue;
                }

                onMetadataHealth(living, (Float) value.getObject());
                return;
            }

            return;
        }

        if (packet instanceof S19PacketEntityStatus status) {
            Entity entity = status.getEntity(mc.theWorld);

            if (!(entity instanceof EntityLivingBase living) || living == mc.thePlayer) {
                return;
            }

            int opCode = status.getOpCode();

            if (opCode == 3) {
                Tracker tracker = getOrCreate(living);
                tracker.health = 0.0F;
                tracker.pendingHits.clear();
                tracker.hurtTicks = 0;
                tracker.lastDamage = 0.0F;
            } else if (opCode == 2) {
                Tracker tracker = getOrCreate(living);
                tracker.hurtTicks = Math.max(tracker.hurtTicks, 20);
                long now = System.currentTimeMillis();
                tracker.pendingHits.removeIf(pending -> now - pending.time > PENDING_TIMEOUT);

                if (!tracker.pendingHits.isEmpty()) {
                    PendingHit applied = tracker.pendingHits.remove(0);
                    applyPending(tracker, applied);
                    tracker.pendingHits.removeIf(pending -> pending.time >= applied.time
                            && pending.time - applied.time <= HURT_WINDOW
                            && pending.raw <= applied.raw);
                }
            }
        }
    }

    public static void tick() {
        if (mc.theWorld == null || mc.thePlayer == null) {
            TRACKERS.clear();
            serverSlot = -1;
            return;
        }

        Iterator<Map.Entry<Integer, Tracker>> iterator = TRACKERS.entrySet().iterator();

        while (iterator.hasNext()) {
            Tracker tracker = iterator.next().getValue();

            if (tracker.entity == null || tracker.entity.worldObj != mc.theWorld) {
                iterator.remove();
                continue;
            }

            if (tracker.hurtTicks > 0) {
                tracker.hurtTicks--;
            }

            if (!tracker.pendingHits.isEmpty()) {
                long now = System.currentTimeMillis();
                tracker.pendingHits.removeIf(pending -> now - pending.time > PENDING_TIMEOUT);
            }
        }
    }

    public static void clear() {
        TRACKERS.clear();
        serverSlot = -1;
    }

    private static Tracker getOrCreate(EntityLivingBase entity) {
        Tracker tracker = TRACKERS.get(entity.getEntityId());

        if (tracker != null && tracker.entity == entity) {
            return tracker;
        }

        tracker = new Tracker(entity);
        TRACKERS.put(entity.getEntityId(), tracker);
        return tracker;
    }

    private static float attackDamage(ItemStack stack) {
        if (stack == null) {
            return 0.0F;
        }

        Multimap<String, AttributeModifier> modifiers = stack.getAttributeModifiers();
        float damage = 0.0F;

        for (AttributeModifier modifier : modifiers.get(SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName())) {
            if (modifier.getOperation() == 0) {
                damage += (float) modifier.getAmount();
            }
        }

        return damage;
    }

    private static float computeRawDamage(EntityLivingBase target) {
        EntityPlayer player = mc.thePlayer;
        ItemStack held = serverSlot >= 0 ? player.inventory.getStackInSlot(serverSlot) : player.getHeldItem();
        ItemStack local = player.inventory.getCurrentItem();

        float damage = (float) player.getEntityAttribute(SharedMonsterAttributes.attackDamage).getAttributeValue();

        if (held != local) {
            damage -= attackDamage(local);
            damage += attackDamage(held);
        }

        float enchant = EnchantmentHelper.getModifierForCreature(held, target.getCreatureAttribute());
        boolean critical = player.fallDistance > 0.0F
                && !player.onGround
                && !player.isOnLadder()
                && !player.isInWater()
                && !player.isPotionActive(Potion.blindness)
                && player.ridingEntity == null;

        if (critical && damage > 0.0F) {
            damage *= 1.5F;
        }

        return damage + enchant;
    }

    private static float mitigate(EntityLivingBase target, float damage) {
        if (damage <= 0.0F) {
            return 0.0F;
        }

        if (target instanceof EntityPlayer player && player.isBlocking()) {
            damage = (1.0F + damage) * 0.5F;
        }

        int armor = Math.min(20, Math.max(0, target.getTotalArmorValue()));
        damage = damage * (float) (25 - armor) / 25.0F;

        PotionEffect resistance = target.getActivePotionEffect(Potion.resistance);

        if (resistance != null) {
            int reduction = Math.min(20, (resistance.getAmplifier() + 1) * 5);
            damage = damage * (float) (25 - reduction) / 25.0F;
        }

        if (damage <= 0.0F) {
            return 0.0F;
        }

        int protection = Math.min(20, EnchantmentHelper.getEnchantmentModifierDamage(target.getInventory(),
                DamageSource.causePlayerDamage(mc.thePlayer)));

        if (protection > 0) {
            damage = damage * (float) (25 - protection) / 25.0F;
        }

        if (damage <= 0.0F) {
            return 0.0F;
        }

        float absorption = Math.max(0.0F, target.getAbsorptionAmount());

        if (absorption > 0.0F) {
            damage = Math.max(damage - absorption, 0.0F);
        }

        return damage;
    }

    private static void applyPending(Tracker tracker, PendingHit pending) {
        tracker.health = Math.max(0.0F, tracker.health - pending.damage);
        tracker.damageSinceSpawn += pending.damage;
    }

    private static void onAttack(EntityLivingBase target) {
        Tracker tracker = getOrCreate(target);

        if (tracker.maxHealth <= 0.0F || tracker.health <= 0.0F) {
            return;
        }

        float raw = computeRawDamage(target);

        if (raw <= 0.0F) {
            return;
        }

        float amount = raw;

        if (tracker.hurtTicks > target.maxHurtResistantTime / 2) {
            if (raw <= tracker.lastDamage) {
                return;
            }

            amount = raw - tracker.lastDamage;
        }

        tracker.lastDamage = raw;

        float damage = mitigate(target, amount);

        if (damage <= 0.0F) {
            return;
        }

        tracker.pendingHits.add(new PendingHit(tracker.health, Math.max(0.0F, tracker.health - damage), damage, raw));

        if (tracker.pendingHits.size() > 8) {
            tracker.pendingHits.remove(0);
        }
    }

    private static void onMetadataHealth(EntityLivingBase entity, float rawHealth) {
        Tracker tracker = getOrCreate(entity);
        tracker.lastServerHealth = rawHealth;

        if (rawHealth <= 0.0F) {
            tracker.health = 0.0F;
            tracker.pendingHits.clear();
            return;
        }

        long now = System.currentTimeMillis();
        tracker.pendingHits.removeIf(pending -> now - pending.time > PENDING_TIMEOUT);

        if (tracker.spoofed) {
            if (!tracker.pendingHits.isEmpty()) {
                PendingHit applied = tracker.pendingHits.remove(0);
                applyPending(tracker, applied);
                tracker.pendingHits.removeIf(pending -> pending.time >= applied.time
                        && pending.time - applied.time <= HURT_WINDOW
                        && pending.raw <= applied.raw);
            } else if (tracker.health <= 0.0F) {
                tracker.reset(rawHealth);
            }

            return;
        }

        if (tracker.pendingHits.isEmpty()) {
            tracker.health = Math.min(rawHealth, tracker.maxHealth);
            return;
        }

        for (int i = 0; i < tracker.pendingHits.size(); i++) {
            PendingHit pending = tracker.pendingHits.get(i);
            boolean exact = Math.abs(rawHealth - pending.predicted) <= MATCH_EPSILON;
            boolean mitigated = rawHealth <= pending.previous + MATCH_EPSILON
                    && rawHealth >= pending.predicted - MATCH_EPSILON;

            if (!exact && !mitigated) {
                continue;
            }

            tracker.health = Math.min(rawHealth, tracker.maxHealth);

            for (int j = 0; j <= i; j++) {
                tracker.pendingHits.remove(0);
            }

            if (exact) {
                tracker.mismatches = 0;
            }

            return;
        }

        PendingHit applied = tracker.pendingHits.remove(0);
        applyPending(tracker, applied);
        tracker.mismatches++;

        if (tracker.mismatches >= MAX_MISMATCHES) {
            tracker.spoofed = true;
            tracker.pendingHits.clear();
            tracker.health = Math.max(0.0F, tracker.maxHealth - tracker.damageSinceSpawn);
        }
    }

    private static final class Tracker {
        private final EntityLivingBase entity;
        private final float maxHealth;
        private final List<PendingHit> pendingHits = new ArrayList<>();
        private float health;
        private float lastServerHealth;
        private float damageSinceSpawn;
        private float lastDamage;
        private int hurtTicks;
        private int mismatches;
        private boolean spoofed;

        private Tracker(EntityLivingBase entity) {
            this.entity = entity;
            this.maxHealth = Math.max(1.0F, entity.getMaxHealth());
            float raw = entity.getHealth();
            this.health = raw > 0.0F ? Math.min(raw, maxHealth) : maxHealth;
            this.lastServerHealth = raw;
        }

        private void reset(float rawHealth) {
            health = Math.min(rawHealth, maxHealth);
            damageSinceSpawn = 0.0F;
            lastDamage = 0.0F;
            hurtTicks = 0;
            mismatches = 0;
            pendingHits.clear();
        }
    }

    private static final class PendingHit {
        private final float previous;
        private final float predicted;
        private final float damage;
        private final float raw;
        private final long time;

        private PendingHit(float previous, float predicted, float damage, float raw) {
            this.previous = previous;
            this.predicted = predicted;
            this.damage = damage;
            this.raw = raw;
            this.time = System.currentTimeMillis();
        }
    }
}
