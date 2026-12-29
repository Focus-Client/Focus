package unlegit.focus.modules.impl.combat;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.*;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.util.*;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.components.impl.BadPacketsComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class AutoProjectileModule extends Module {

    public AutoProjectileModule() {
        super("Auto Projectile", "Throws snowballs, eggs and rod casts using exact projectile prediction.", ModuleCategory.COMBAT);
    }

    public static final SectionSetting targetingSection = section("Targeting");
    public static final NumberSetting minRange = targetingSection.number("Min Range", 3.5, 0.0, 10.0, 0.1);
    public static final NumberSetting maxRange = targetingSection.number("Max Range", 12.0, 4.0, 20.0, 0.5);
    public static final BoolSetting onlyWithKillAura = targetingSection.bool("Only With KillAura", true);
    public static final BoolSetting teammates = targetingSection.bool("Teammates", false);

    public static final SectionSetting itemsSection = section("Items");
    public static final BoolSetting useThrowables = itemsSection.bool("Snowballs & Eggs", true);
    public static final BoolSetting useRod = itemsSection.bool("Fishing Rod", true);

    public static final SectionSetting accuracySection = section("Accuracy");
    public static final NumberSetting minHitChance = accuracySection.number("Min Hit Chance", 75.0, 30.0, 100.0, 5.0);
    public static final NumberSetting latencyOffset = accuracySection.number("Latency Offset", 0.0, -3.0, 3.0, 0.25);

    public static final SectionSetting timingSection = section("Timing");
    public static final NumberSetting minDelay = timingSection.number("Min Delay", 6.0, 0.0, 40.0, 1.0);
    public static final NumberSetting maxDelay = timingSection.number("Max Delay", 10.0, 0.0, 40.0, 1.0);

    private static final int MAX_FLIGHT_TICKS = 80;
    private static final int TABLE_SIZE = MAX_FLIGHT_TICKS + 64;
    private static final int HISTORY_SIZE = 5;
    private static final int MIN_SAMPLES = 3;
    private static final int MAX_AGE = 3;
    private static final int MAX_AIM_TICKS = 6;
    private static final int HOOK_MAX_TICKS = 40;
    private static final int HIT_SAMPLES = 32;
    private static final float ROTATION_SPEED = 10.0F;
    private static final float LAUNCH_FACTOR = 0.4F;
    private static final float LAUNCH_VELOCITY = 1.5F;
    private static final double SPREAD = 0.007499999832361937D;
    private static final double COLLISION_BORDER = 0.3F;
    private static final double VELOCITY_SIGMA = 0.02;

    private enum State {
        IDLE, AIMING, HOLDING
    }

    private enum Projectile {
        THROWN(0.03F, 0.99F, false, false),
        HOOK(0.03999999910593033D, 0.92F, true, true);

        private final double gravity;
        private final double drag;
        private final boolean gravityFirst;
        private final boolean ignoreBoxless;

        Projectile(double gravity, double drag, boolean gravityFirst, boolean ignoreBoxless) {
            this.gravity = gravity;
            this.drag = drag;
            this.gravityFirst = gravityFirst;
            this.ignoreBoxless = ignoreBoxless;
        }
    }

    private State state = State.IDLE;
    private Projectile projectile = Projectile.THROWN;
    private EntityLivingBase tracked;
    private final List<double[]> history = new ArrayList<>();
    private int slot = -1;
    private int aimTicks;
    private int holdTicks;
    private int holdLimit;
    private int nextDelay;
    private int ticksSinceThrow = 1000;
    private float lastFlight;
    private boolean overriding;
    private boolean awaitingThrow;

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            reset();
            return;
        }

        if (getSuffix() != String.valueOf(maxDelay.getValue().intValue()))
            setSuffix(String.valueOf(maxDelay.getValue().intValue()));

        ticksSinceThrow++;

        EntityLivingBase candidate = resolveCandidate();
        track(candidate);

        if (state == State.HOLDING) {
            holdTicks++;
            if (holdTicks >= holdLimit) {
                finish();
            }
            return;
        }

        // the block was released on an earlier tick, the throw goes out on a clean tick
        if (awaitingThrow) {
            if (KillAuraModule.autoBlocking || mc.thePlayer.isUsingItem()) {
                if (!releaseBlock()) return;
            }

            if (throwItem()) awaitingThrow = false;
            return;
        }

        ScaffoldModule scaffold = Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);
        boolean scaffolding = scaffold != null && scaffold.isEnabled();
        setCancelled(scaffolding);

        if (scaffolding || candidate == null || candidate.isDead || history.size() < MIN_SAMPLES) {
            cancelAim();
            return;
        }

        if (onlyWithKillAura.getValue() && KillAuraModule.target == null) {
            cancelAim();
            return;
        }

        if (!PlayerUtils.canSeeEntity(candidate)) {
            cancelAim();
            return;
        }

        double distance = mc.thePlayer.getDistanceToEntity(candidate);
        if (distance < minRange.getValue().doubleValue() || distance > maxRange.getValue().doubleValue()) {
            cancelAim();
            return;
        }

        float[] aim;

        if (state == State.AIMING) {
            slot = findSlot(projectile);
            if (slot == -1) {
                cancelAim();
                return;
            }

            if (hitChance(candidate, currentRotation()) >= minHitChance.getValue().doubleValue() / 100.0) {
                launch();
                return;
            }

            if (aimTicks >= maxAimTicks()) {
                launch();
                return;
            }

            aim = solve(candidate, projectile);
        } else {
            if (ticksSinceThrow < nextDelay) return;

            aim = selectAndSolve(candidate);
            if (aim != null) {
                state = State.AIMING;
                aimTicks = 0;
            }
        }

        if (aim == null) {
            cancelAim();
            return;
        }

        claimAura();
        aimTicks++;

        float yaw = mc.thePlayer.rotationYaw + MathHelper.wrapAngleTo180_float(aim[0] - mc.thePlayer.rotationYaw);
        float pitch = MathHelper.clamp_float(aim[1], -90.0F, 90.0F);
        RotationComponent.setRotations(new float[]{yaw, pitch}, ROTATION_SPEED, KillAuraModule.moveFix.getValue());
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    @Override
    public void onEnable() {
        reset();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        reset();
        super.onDisable();
    }

    private EntityLivingBase resolveCandidate() {
        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        boolean auraActive = aura != null && aura.isEnabled();

        if (auraActive && KillAuraModule.target != null) {
            return KillAuraModule.target;
        }

        Entity nearest = PlayerUtils.getNearestTarget(maxRange.getValue().floatValue(), teammates.getValue());
        return nearest instanceof EntityLivingBase living ? living : null;
    }

    private void launch() {
        // a release can't share its tick with the slot change or the use packet,
        // so the block is released now and the item is thrown on the next tick
        if (KillAuraModule.autoBlocking || mc.thePlayer.isUsingItem()) {
            if (!releaseBlock()) return;
            awaitingThrow = true;
            return;
        }

        if (throwItem()) awaitingThrow = false;
    }

    private boolean throwItem() {
        // a slot change in a tick that already has an attack, use or release packet trips a PacketOrderE flag
        if (BadPacketsComponent.isAttack() || BadPacketsComponent.isUse() || BadPacketsComponent.isRelease())
            return false;

        int found = slot >= 0 ? slot : findSlot(projectile);
        if (found == -1) {
            cancelAim();
            scheduleNext();
            return true;
        }

        slot = found;
        SlotUtils.swap(slot, true);
        mc.playerController.syncCurrentPlayItem(); // send the held item change before the use packet

        ItemStack stack = mc.thePlayer.getHeldItem();
        if (stack == null) {
            SlotUtils.swapBack();
            cancelAim();
            scheduleNext();
            return true;
        }

        mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, stack);

        holdTicks = 0;
        holdLimit = projectile == Projectile.HOOK ? MathHelper.clamp_int((int) Math.ceil(lastFlight) + 2, 4, HOOK_MAX_TICKS) : 1;
        state = State.HOLDING;
        KillAuraModule.rotationOverride = false;
        scheduleNext();
        return true;
    }

    private void finish() {
        SlotUtils.swapBack();
        restoreAura();
        state = State.IDLE;
        slot = -1;
        aimTicks = 0;
        holdTicks = 0;
    }

    private void cancelAim() {
        restoreAura();
        state = State.IDLE;
        slot = -1;
        aimTicks = 0;
    }

    private void reset() {
        if (state == State.HOLDING && mc.thePlayer != null) {
            SlotUtils.swapBack();
        }

        restoreAura();
        state = State.IDLE;
        slot = -1;
        aimTicks = 0;
        holdTicks = 0;
        awaitingThrow = false;
        tracked = null;
        history.clear();
        ticksSinceThrow = 1000;
        nextDelay = 0;
    }

    private void claimAura() {
        KillAuraModule.rotationOverride = true;
        KillAuraModule.canAttack = false;
        KillAuraModule.externalControl = true;
        overriding = true;
    }

    private void restoreAura() {
        if (!overriding) return;
        KillAuraModule.rotationOverride = false;
        KillAuraModule.canAttack = true;
        KillAuraModule.externalControl = false;
        overriding = false;
    }

    private boolean releaseBlock() {
        if (!mc.thePlayer.isUsingItem() && !KillAuraModule.autoBlocking) return true;

        // Grim's PacketOrderI flags a release after an attack or a use packet in the same tick,
        // so the release waits for a clean tick
        if (BadPacketsComponent.isAttack() || BadPacketsComponent.isUse() || BadPacketsComponent.isRelease())
            return false;

        mc.gameSettings.keyBindUseItem.setPressed(false);

        if (mc.thePlayer.isUsingItem() && mc.playerController != null) {
            mc.playerController.onStoppedUsingItem(mc.thePlayer);
        } else {
            PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
        }

        KillAuraModule.autoBlocking = false;
        return true;
    }

    private void scheduleNext() {
        ticksSinceThrow = 0;
        int a = minDelay.getValue().intValue();
        int b = maxDelay.getValue().intValue();
        nextDelay = ThreadLocalRandom.current().nextInt(Math.min(a, b), Math.max(a, b) + 1);
    }

    private int findSlot(Projectile type) {
        if (type == Projectile.THROWN && !useThrowables.getValue()) return -1;
        if (type == Projectile.HOOK && (!useRod.getValue() || mc.thePlayer.fishEntity != null)) return -1;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null) continue;

            Item item = stack.getItem();
            boolean match = type == Projectile.THROWN
                    ? item instanceof ItemSnowball || item instanceof ItemEgg
                    : item instanceof ItemFishingRod;

            if (match) return i;
        }

        return -1;
    }

    private float[] selectAndSolve(EntityLivingBase target) {
        for (Projectile type : Projectile.values()) {
            int found = findSlot(type);
            if (found == -1) continue;

            float[] aim = solve(target, type);
            if (aim == null) continue;

            projectile = type;
            slot = found;
            return aim;
        }

        return null;
    }

    private int maxAimTicks() {
        return projectile == Projectile.HOOK ? HOOK_MAX_TICKS : MAX_AIM_TICKS;
    }

    private float[] currentRotation() {
        return RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
    }

    private void track(EntityLivingBase candidate) {
        if (candidate != tracked) {
            tracked = candidate;
            history.clear();
        }

        if (candidate == null) return;

        double[] position = serverPosition(candidate);

        if (!history.isEmpty()) {
            double[] last = history.get(history.size() - 1);
            if (Math.abs(position[0] - last[0]) > 8.0 || Math.abs(position[1] - last[1]) > 8.0 || Math.abs(position[2] - last[2]) > 8.0) {
                history.clear();
            }
        }

        history.add(position);

        if (history.size() > HISTORY_SIZE) {
            history.remove(0);
        }
    }

    private double[] serverPosition(Entity entity) {
        if (entity.serverPosX == 0 && entity.serverPosY == 0 && entity.serverPosZ == 0) {
            return new double[]{entity.posX, entity.posY, entity.posZ};
        }

        return new double[]{entity.serverPosX / 32.0, entity.serverPosY / 32.0, entity.serverPosZ / 32.0};
    }

    private double latency(boolean aiming) {
        NetHandlerPlayClient handler = mc.getNetHandler();
        NetworkPlayerInfo info = handler == null ? null : handler.getPlayerInfo(mc.thePlayer.getUniqueID());
        double ping = info == null ? 0.0 : info.getResponseTime();
        double ticks = ping / 50.0 + (aiming ? 1.0 : 0.0) + latencyOffset.getValue().doubleValue();
        return MathHelper.clamp_double(ticks, 0.0, 20.0);
    }

    private Prediction predict(EntityLivingBase target, boolean aiming) {
        return new Prediction(target, latency(aiming));
    }

    private double hitChance(EntityLivingBase target, float[] rotation) {
        Prediction prediction = predict(target, false);

        if (!hits(projectile, launchState(rotation[0], rotation[1], 0.0, 0.0, 0.0), prediction, 0.0, 0.0)) {
            return 0.0;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        int hit = 0;

        for (int i = 0; i < HIT_SAMPLES; i++) {
            double[] state = launchState(
                    rotation[0],
                    rotation[1],
                    random.nextGaussian() * SPREAD,
                    random.nextGaussian() * SPREAD,
                    random.nextGaussian() * SPREAD
            );

            if (hits(projectile, state, prediction, random.nextGaussian() * VELOCITY_SIGMA, random.nextGaussian() * VELOCITY_SIGMA)) {
                hit++;
            }
        }

        return hit / (double) HIT_SAMPLES;
    }

    private float[] solve(EntityLivingBase target, Projectile type) {
        Prediction prediction = predict(target, true);
        double px = mc.thePlayer.posX;
        double pz = mc.thePlayer.posZ;

        double t = Math.max(1.0, Math.hypot(prediction.centerX(0.0) - px, prediction.centerZ(0.0) - pz) / 1.2);
        float yaw = yawTowards(px, pz, prediction.centerX(t), prediction.centerZ(t));

        for (int i = 0; i < 3; i++) {
            double[] solution = solvePitch(type, yaw, prediction);
            if (solution == null) return null;

            t = solution[1];
            double[] origin = launchState(yaw, 0.0F, 0.0, 0.0, 0.0);
            yaw = yawTowards(origin[0], origin[2], prediction.centerX(t), prediction.centerZ(t));
        }

        double[] solution = solvePitch(type, yaw, prediction);
        if (solution == null) return null;

        lastFlight = (float) solution[1];
        return new float[]{yaw, (float) solution[0]};
    }

    private float yawTowards(double fromX, double fromZ, double toX, double toZ) {
        return (float) (Math.toDegrees(Math.atan2(toZ - fromZ, toX - fromX)) - 90.0);
    }

    private double[] solvePitch(Projectile type, float yaw, Prediction prediction) {
        double previousPitch = 0.0;
        double previousError = Double.NaN;

        for (double pitch = 80.0; pitch >= -85.0; pitch -= 0.5) {
            double[] result = crossing(type, yaw, (float) pitch, prediction);

            if (result == null) {
                previousError = Double.NaN;
                continue;
            }

            if (!Double.isNaN(previousError) && previousError < 0.0 && result[0] >= 0.0) {
                double low = previousPitch;
                double high = pitch;
                double bestPitch = pitch;
                double[] best = result;

                for (int i = 0; i < 20; i++) {
                    double mid = (low + high) / 2.0;
                    double[] sample = crossing(type, yaw, (float) mid, prediction);
                    if (sample == null) break;

                    bestPitch = mid;
                    best = sample;

                    if (sample[0] < 0.0) {
                        low = mid;
                    } else {
                        high = mid;
                    }
                }

                return new double[]{bestPitch, best[1]};
            }

            previousError = result[0];
            previousPitch = pitch;
        }

        return null;
    }

    private double[] crossing(Projectile type, float yaw, float pitch, Prediction prediction) {
        double[] s = launchState(yaw, pitch, 0.0, 0.0, 0.0);
        double ox = s[0];
        double oz = s[2];

        double previousDiff = -Math.hypot(prediction.centerX(0.0) - ox, prediction.centerZ(0.0) - oz);
        if (previousDiff >= 0.0) return null;

        double previousY = s[1];
        double previousTargetY = prediction.centerY(0.0);

        for (int k = 1; k <= MAX_FLIGHT_TICKS; k++) {
            advance(type, s);

            double targetX = prediction.centerX(k);
            double targetY = prediction.centerY(k);
            double targetZ = prediction.centerZ(k);
            double diff = Math.hypot(s[0] - ox, s[2] - oz) - Math.hypot(targetX - ox, targetZ - oz);

            if (diff >= 0.0) {
                double f = previousDiff / (previousDiff - diff);
                double projectileY = previousY + (s[1] - previousY) * f;
                double aimY = previousTargetY + (targetY - previousTargetY) * f;
                return new double[]{projectileY - aimY, k - 1 + f};
            }

            previousDiff = diff;
            previousY = s[1];
            previousTargetY = targetY;

            if (Math.hypot(s[3], s[5]) < 0.02) return null;
        }

        return null;
    }

    private boolean hits(Projectile type, double[] s, Prediction prediction, double velocityErrorX, double velocityErrorZ) {
        for (int k = 1; k <= MAX_FLIGHT_TICKS; k++) {
            Vec3 start = new Vec3(s[0], s[1], s[2]);
            Vec3 end = new Vec3(s[0] + s[3], s[1] + s[4], s[2] + s[5]);

            MovingObjectPosition block = type.ignoreBoxless
                    ? mc.theWorld.rayTraceBlocks(start, end, false, true, false)
                    : mc.theWorld.rayTraceBlocks(start, end);

            boolean blocked = block != null;
            if (blocked) {
                end = block.hitVec;
            }

            if (prediction.box(k, velocityErrorX, velocityErrorZ).calculateIntercept(start, end) != null) {
                return true;
            }

            if (blocked || s[1] < -64.0) return false;

            advance(type, s);
        }

        return false;
    }

    private void advance(Projectile type, double[] s) {
        s[0] += s[3];
        s[1] += s[4];
        s[2] += s[5];

        if (type.gravityFirst) {
            s[4] -= type.gravity;
        }

        s[3] *= type.drag;
        s[4] *= type.drag;
        s[5] *= type.drag;

        if (!type.gravityFirst) {
            s[4] -= type.gravity;
        }
    }

    private double[] launchState(float yaw, float pitch, double gaussianX, double gaussianY, double gaussianZ) {
        float yawRad = yaw / 180.0F * (float) Math.PI;
        float pitchRad = pitch / 180.0F * (float) Math.PI;

        double x = mc.thePlayer.posX - (double) (MathHelper.cos(yawRad) * 0.16F);
        double y = mc.thePlayer.posY + (double) mc.thePlayer.getEyeHeight() - 0.10000000149011612D;
        double z = mc.thePlayer.posZ - (double) (MathHelper.sin(yawRad) * 0.16F);

        double mx = (double) (-MathHelper.sin(yawRad) * MathHelper.cos(pitchRad) * LAUNCH_FACTOR);
        double my = (double) (-MathHelper.sin(pitchRad) * LAUNCH_FACTOR);
        double mz = (double) (MathHelper.cos(yawRad) * MathHelper.cos(pitchRad) * LAUNCH_FACTOR);

        float length = MathHelper.sqrt_double(mx * mx + my * my + mz * mz);

        mx = mx / (double) length + gaussianX;
        my = my / (double) length + gaussianY;
        mz = mz / (double) length + gaussianZ;

        mx *= LAUNCH_VELOCITY;
        my *= LAUNCH_VELOCITY;
        mz *= LAUNCH_VELOCITY;

        return new double[]{x, y, z, mx, my, mz};
    }

    private final class Prediction {
        private final double[] xs = new double[TABLE_SIZE];
        private final double[] ys = new double[TABLE_SIZE];
        private final double[] zs = new double[TABLE_SIZE];
        private final double halfWidth;
        private final double height;
        private final double shift;

        private Prediction(EntityLivingBase entity, double latency) {
            AxisAlignedBB bounds = entity.getEntityBoundingBox();
            halfWidth = (bounds.maxX - bounds.minX) / 2.0;
            height = bounds.maxY - bounds.minY;

            int intervals = history.size() - 1;
            double[] first = history.get(0);
            double[] last = history.get(intervals);

            double vx = (last[0] - first[0]) / intervals;
            double vy = MathHelper.clamp_double((last[1] - first[1]) / intervals, -3.0, 3.0);
            double vz = (last[2] - first[2]) / intervals;

            int age = 0;
            for (int i = intervals; i > 0 && age < MAX_AGE; i--) {
                if (!Arrays.equals(history.get(i), history.get(i - 1))) break;
                age++;
            }

            shift = latency + age;

            double groundY = Double.NEGATIVE_INFINITY;
            if (!entity.onGround) {
                MovingObjectPosition ground = mc.theWorld.rayTraceBlocks(
                        new Vec3(last[0], last[1] + 0.1, last[2]),
                        new Vec3(last[0], last[1] - 16.0, last[2])
                );

                if (ground != null) {
                    groundY = ground.hitVec.yCoord;
                }
            }

            double x = last[0];
            double y = last[1];
            double z = last[2];

            xs[0] = x;
            ys[0] = y;
            zs[0] = z;

            for (int i = 1; i < TABLE_SIZE; i++) {
                x += vx;
                z += vz;

                if (!entity.onGround) {
                    vy = (vy - 0.08) * 0.98;
                    y += vy;

                    if (y < groundY) {
                        y = groundY;
                        vy = 0.0;
                    }
                }

                xs[i] = x;
                ys[i] = y;
                zs[i] = z;
            }
        }

        private double sample(double[] table, double time) {
            double t = MathHelper.clamp_double(time, 0.0, TABLE_SIZE - 1.001);
            int index = (int) t;
            return table[index] + (table[index + 1] - table[index]) * (t - index);
        }

        private double centerX(double k) {
            return sample(xs, shift + k);
        }

        private double centerY(double k) {
            return sample(ys, shift + k) + height / 2.0;
        }

        private double centerZ(double k) {
            return sample(zs, shift + k);
        }

        private AxisAlignedBB box(double k, double velocityErrorX, double velocityErrorZ) {
            double time = shift + k;
            double x = sample(xs, time) + velocityErrorX * time;
            double y = sample(ys, time);
            double z = sample(zs, time) + velocityErrorZ * time;

            return new AxisAlignedBB(
                    x - halfWidth - COLLISION_BORDER,
                    y - COLLISION_BORDER,
                    z - halfWidth - COLLISION_BORDER,
                    x + halfWidth + COLLISION_BORDER,
                    y + height + COLLISION_BORDER,
                    z + halfWidth + COLLISION_BORDER
            );
        }
    }
}