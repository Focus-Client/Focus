package unlegit.focus.modules.impl.combat;

import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.AntiBotModule;
import unlegit.focus.utilities.impl.player.PlayerUtils;

import java.util.List;

public class BowAimbotModule extends Module {

    public BowAimbotModule() {
        super("Bow Aimbot", "Aims your bow at the target using movement prediction", ModuleCategory.COMBAT);
    }

    public static final SectionSetting targetingSection = section("Targeting");
    public static final BoolSetting onlyKillAura = targetingSection.bool("Only Kill Aura", false);
    public static final NumberSetting minRange = targetingSection.number("Min Range", 3.0, 0.0, 10.0, 0.5);
    public static final NumberSetting maxRange = targetingSection.number("Max Range", 40.0, 5.0, 100.0, 1.0);
    public static final BoolSetting throughWalls = targetingSection.bool("Through Walls", true);
    public static final BoolSetting teammates = targetingSection.bool("Teammates", false);

    public static final SectionSetting rotationSection = section("Rotations");
    public static final NumberSetting rotationSpeed = rotationSection.number("Rotation Speed", 10.0, 1.0, 10.0, 0.5);
    public static final BoolSetting moveFix = rotationSection.bool("Move Fix", true);

    public static final SectionSetting predictionSection = section("Prediction");
    public static final BoolSetting pingCompensation = predictionSection.bool("Ping Compensation", true);
    public static final BoolSetting predictSelf = predictionSection.bool("Predict Own Movement", true);

    public static final SectionSetting firingSection = section("Firing");
    public static final BoolSetting autoShoot = firingSection.bool("Auto Shoot", true);
    public static final NumberSetting minDraw = firingSection.number("Min Draw", 100.0, 10.0, 100.0, 5.0, () -> autoShoot.getValue());
    public static final NumberSetting chargeSafety = firingSection.number("Charge Safety", 1.0, 0.0, 3.0, 1.0, () -> autoShoot.getValue());
    public static final NumberSetting hitMargin = firingSection.number("Hit Margin", 0.1, 0.0, 0.3, 0.05, () -> autoShoot.getValue());
    public static final NumberSetting spreadSafety = firingSection.number("Spread Safety", 2.0, 0.0, 4.0, 0.25, () -> autoShoot.getValue());

    private static final double ARROW_GRAVITY = 0.05000000074505806D;
    private static final double ARROW_DRAG = 0.9900000095367432D;
    private static final double TARGET_GRAVITY = 0.08D;
    private static final double TARGET_DRAG = 0.9800000190734863D;
    private static final double HITBOX_EXPAND = 0.3D;
    private static final double SPREAD_SIGMA = 0.007499999832361937D;
    private static final double LAUNCH_HEIGHT_OFFSET = 0.10000000149011612D;
    private static final float LAUNCH_SIDE_OFFSET = 0.16F;
    private static final double FULL_DRAW_TICKS = 20.0D;
    private static final double MIN_POWER = 0.1D;
    private static final int CHARGE_LAG_TICKS = 1;
    private static final int MAX_FLIGHT_TICKS = 64;
    private static final double MAX_LAG_TICKS = 10.0D;
    private static final int PATH_TICKS = 80;
    private static final int HISTORY = 5;
    private static final double TELEPORT_DISTANCE_SQ = 64.0D;
    private static final double SCAN_STEP = 0.1D;
    private static final int REFINE_PASSES = 6;
    private static final double CONVERGENCE = 1.0E-5D;

    private final double[] historyX = new double[HISTORY];
    private final double[] historyY = new double[HISTORY];
    private final double[] historyZ = new double[HISTORY];
    private int historySize;
    private EntityLivingBase tracked;
    private TargetModel plannedModel;
    private float[] aimAngles;
    private boolean pendingRelease;

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (pendingRelease) {
            if (isDrawingBow()) {
                mc.playerController.onStoppedUsingItem(mc.thePlayer);
            }
            pendingRelease = false;
            aimAngles = null;
            plannedModel = null;
        }

        aimAngles = null;
        plannedModel = null;

        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null || !isDrawingBow()) {
            resetTracking();
            return;
        }

        EntityLivingBase target = resolveTarget();

        if (target == null) {
            resetTracking();
            return;
        }

        track(target);

        if (!PlayerUtils.canSeeEntity(target)) {
            resetTracking();
            return;
        }

        float power = bowPower(plannedServerCharge());

        if ((double) power < MIN_POWER) {
            return;
        }

        TargetModel model = TargetModel.of(target, historyX, historyY, historyZ, historySize, latencyTicks());
        Shooter shooter = Shooter.predicted();
        float[] angles = computeAngles(shooter, model, launchSpeed(power));

        if (angles == null) {
            return;
        }

        RotationComponent.MoveFix fix = moveFix.getValue() ? RotationComponent.MoveFix.SILENT : RotationComponent.MoveFix.OFF;

        RotationComponent.setRotations(angles, rotationSpeed.getValue().floatValue(), fix);
        aimAngles = angles;
        plannedModel = model;
        pendingRelease = shouldRelease(model);
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
    }

    @Override
    public void onDisable() {
        aimAngles = null;
        plannedModel = null;
        pendingRelease = false;
        resetTracking();
        super.onDisable();
    }

    public static float[] getBowAngles(Entity entity) {
        if (mc.thePlayer == null || mc.theWorld == null || entity == null) {
            return new float[]{0.0F, 0.0F};
        }

        float power = 1.0F;

        if (isUsingBow()) {
            power = bowPower(chargeTicks());
        }

        float[] fallback = new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};

        if ((double) power < MIN_POWER) {
            return fallback;
        }

        TargetModel model = TargetModel.of(entity, null, null, null, 0, latencyTicks());
        float[] angles = computeAngles(Shooter.current(), model, launchSpeed(power));

        return angles != null ? angles : fallback;
    }

    private static boolean isUsingBow() {
        return mc.thePlayer.isUsingItem()
                && mc.thePlayer.getItemInUse() != null
                && mc.thePlayer.getItemInUse().getItem() instanceof ItemBow;
    }

    private static int chargeTicks() {
        ItemStack using = mc.thePlayer.getItemInUse();

        if (using == null) {
            return 0;
        }

        return using.getItem().getMaxItemUseDuration(using) - mc.thePlayer.getItemInUseCount();
    }

    private static float bowPower(int charge) {
        if (charge < 0) {
            return 0.0F;
        }

        float f = (float) charge / 20.0F;
        f = (f * f + f * 2.0F) / 3.0F;

        return f > 1.0F ? 1.0F : f;
    }

    private static float launchSpeed(float power) {
        return power * 2.0F * 1.5F;
    }

    private static double latencyTicks() {
        if (!pingCompensation.getValue() || mc.thePlayer == null || mc.getNetHandler() == null) {
            return 0.0D;
        }

        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());

        if (info == null) {
            return 0.0D;
        }

        return MathHelper.clamp_double(info.getResponseTime() / 50.0D, 0.0D, MAX_LAG_TICKS);
    }

    private static double[] launchOrigin(Shooter shooter, float yaw) {
        float radians = yaw / 180.0F * (float) Math.PI;

        return new double[]{
                shooter.x - MathHelper.cos(radians) * LAUNCH_SIDE_OFFSET,
                shooter.y - LAUNCH_HEIGHT_OFFSET,
                shooter.z - MathHelper.sin(radians) * LAUNCH_SIDE_OFFSET
        };
    }

    private static double[] launchVelocity(float yaw, float pitch, float speed) {
        float yawRadians = yaw / 180.0F * (float) Math.PI;
        float pitchRadians = pitch / 180.0F * (float) Math.PI;

        double vx = -MathHelper.sin(yawRadians) * MathHelper.cos(pitchRadians);
        double vz = MathHelper.cos(yawRadians) * MathHelper.cos(pitchRadians);
        double vy = -MathHelper.sin(pitchRadians);

        float length = MathHelper.sqrt_double(vx * vx + vy * vy + vz * vz);

        vx /= length;
        vy /= length;
        vz /= length;

        return new double[]{vx * speed, vy * speed, vz * speed};
    }

    private static float seedYaw(Shooter shooter, TargetModel model) {
        double[] center = new double[3];
        model.center(model.lag, center);

        return (float) Math.toDegrees(Math.atan2(-(center[0] - shooter.x), center[2] - shooter.z));
    }

    private static float[] computeAngles(Shooter shooter, TargetModel model, float speed) {
        double[] correction = new double[3];
        float yaw = seedYaw(shooter, model);
        float bestYaw = yaw;
        float bestPitch = 0.0F;
        double bestError = Double.MAX_VALUE;

        for (int pass = 0; pass < REFINE_PASSES; pass++) {
            double[] solution = solve(shooter, model, speed, correction, yaw);

            if (solution == null) {
                return null;
            }

            yaw = (float) solution[0];
            float pitch = (float) solution[1];

            double[] residual = residual(shooter, model, yaw, pitch, speed, solution[2]);
            double error = Math.sqrt(residual[0] * residual[0] + residual[1] * residual[1] + residual[2] * residual[2]);

            if (error < bestError) {
                bestError = error;
                bestYaw = yaw;
                bestPitch = pitch;
            }

            if (error < CONVERGENCE) {
                break;
            }

            correction[0] += residual[0];
            correction[1] += residual[1];
            correction[2] += residual[2];
        }

        return new float[]{MathHelper.wrapAngleTo180_float(bestYaw), MathHelper.clamp_float(bestPitch, -90.0F, 90.0F)};
    }

    private static double[] solve(Shooter shooter, TargetModel model, float speed, double[] correction, float yawSeed) {
        float yaw = yawSeed;
        double[] result = null;

        for (int i = 0; i < 4; i++) {
            double[] origin = launchOrigin(shooter, yaw);
            result = solveFrom(origin, model, speed, correction);

            if (result == null) {
                return null;
            }

            float solvedYaw = (float) result[0];
            boolean settled = Math.abs(MathHelper.wrapAngleTo180_float(solvedYaw - yaw)) < 1.0E-4F;
            yaw = solvedYaw;

            if (settled) {
                break;
            }
        }

        return result;
    }

    private static double[] solveFrom(double[] origin, TargetModel model, float speed, double[] correction) {
        double[] out = new double[4];
        double previous = 0.0D;

        for (double t = SCAN_STEP; t <= MAX_FLIGHT_TICKS; t += SCAN_STEP) {
            if (flightError(origin, model, speed, correction, t, out) <= 0.0D) {
                double low = previous;
                double high = t;

                for (int i = 0; i < 48; i++) {
                    double mid = (low + high) * 0.5D;

                    if (flightError(origin, model, speed, correction, mid, out) > 0.0D) {
                        low = mid;
                    } else {
                        high = mid;
                    }
                }

                flightError(origin, model, speed, correction, high, out);

                double yaw = Math.toDegrees(Math.atan2(-out[0], out[2]));
                double pitch = -Math.toDegrees(Math.atan2(out[1], Math.hypot(out[0], out[2])));

                return new double[]{yaw, pitch, high};
            }

            previous = t;
        }

        return null;
    }

    private static double flightError(double[] origin, TargetModel model, float speed, double[] correction, double t, double[] out) {
        double a = (1.0D - Math.pow(ARROW_DRAG, t)) / (1.0D - ARROW_DRAG);

        model.position(model.lag + t, out);

        double dx = out[0] + correction[0] - origin[0];
        double dy = out[1] + model.centerY + correction[1] - origin[1] + ARROW_GRAVITY / (1.0D - ARROW_DRAG) * (t - a);
        double dz = out[2] + correction[2] - origin[2];

        out[0] = dx;
        out[1] = dy;
        out[2] = dz;
        out[3] = a;

        return Math.sqrt(dx * dx + dy * dy + dz * dz) - speed * a;
    }

    private static double[] residual(Shooter shooter, TargetModel model, float yaw, float pitch, float speed, double flightTime) {
        double[] origin = launchOrigin(shooter, yaw);
        double[] velocity = launchVelocity(yaw, pitch, speed);
        int ticks = Math.min(MAX_FLIGHT_TICKS, (int) Math.ceil(flightTime) + 3);

        double ax = origin[0];
        double ay = origin[1];
        double az = origin[2];
        double vx = velocity[0];
        double vy = velocity[1];
        double vz = velocity[2];

        double[] previousTarget = new double[3];
        double[] currentTarget = new double[3];
        double[] best = new double[3];
        double bestSq = Double.MAX_VALUE;

        model.center(model.lag, previousTarget);

        for (int k = 1; k <= ticks; k++) {
            double nx = ax + vx;
            double ny = ay + vy;
            double nz = az + vz;

            model.center(model.lag + k, currentTarget);

            double r0x = previousTarget[0] - ax;
            double r0y = previousTarget[1] - ay;
            double r0z = previousTarget[2] - az;
            double dx = (currentTarget[0] - nx) - r0x;
            double dy = (currentTarget[1] - ny) - r0y;
            double dz = (currentTarget[2] - nz) - r0z;
            double dd = dx * dx + dy * dy + dz * dz;

            double u = dd < 1.0E-12D ? 0.0D : MathHelper.clamp_double(-(r0x * dx + r0y * dy + r0z * dz) / dd, 0.0D, 1.0D);

            double rx = r0x + dx * u;
            double ry = r0y + dy * u;
            double rz = r0z + dz * u;
            double sq = rx * rx + ry * ry + rz * rz;

            if (sq < bestSq) {
                bestSq = sq;
                best[0] = rx;
                best[1] = ry;
                best[2] = rz;
            }

            ax = nx;
            ay = ny;
            az = nz;
            vx *= ARROW_DRAG;
            vy *= ARROW_DRAG;
            vz *= ARROW_DRAG;
            vy -= ARROW_GRAVITY;

            double[] swap = previousTarget;
            previousTarget = currentTarget;
            currentTarget = swap;
        }

        return best;
    }

    private static double hitDistance(Shooter shooter, TargetModel model, float yaw, float pitch, float speed) {
        double[] origin = launchOrigin(shooter, yaw);
        double[] velocity = launchVelocity(yaw, pitch, speed);
        double expand = HITBOX_EXPAND - hitMargin.getValue().doubleValue();
        Vec3 originVec = new Vec3(origin[0], origin[1], origin[2]);

        double px = origin[0];
        double py = origin[1];
        double pz = origin[2];
        double vx = velocity[0];
        double vy = velocity[1];
        double vz = velocity[2];

        for (int k = 1; k <= MAX_FLIGHT_TICKS; k++) {
            double nx = px + vx;
            double ny = py + vy;
            double nz = pz + vz;

            Vec3 from = new Vec3(px, py, pz);
            Vec3 to = new Vec3(nx, ny, nz);
            MovingObjectPosition block = mc.theWorld.rayTraceBlocks(from, to, false, true, false);
            Vec3 end = block != null ? block.hitVec : to;

            MovingObjectPosition entityHit = model.boxAt(model.lag + k, expand).calculateIntercept(from, end);

            if (entityHit != null) {
                return entityHit.hitVec.distanceTo(originVec);
            }

            if (block != null) {
                return -1.0D;
            }

            px = nx;
            py = ny;
            pz = nz;
            vx *= ARROW_DRAG;
            vy *= ARROW_DRAG;
            vz *= ARROW_DRAG;
            vy -= ARROW_GRAVITY;
        }

        return -1.0D;
    }

    private int requiredServerCharge() {
        return (int) Math.ceil(FULL_DRAW_TICKS * minDraw.getValue().doubleValue() / 100.0D) + chargeSafety.getValue().intValue();
    }

    private int plannedServerCharge() {
        int current = chargeTicks();

        return autoShoot.getValue() ? Math.max(current, requiredServerCharge()) : current;
    }

    private boolean shouldRelease(TargetModel model) {
        if (!autoShoot.getValue() || !isDrawingBow()) {
            return false;
        }

        int serverCharge = chargeTicks() - CHARGE_LAG_TICKS;

        if (serverCharge < requiredServerCharge()) {
            return false;
        }

        float power = bowPower(serverCharge);

        if ((double) power < MIN_POWER) {
            return false;
        }

        float[] sent = RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};

        double distance = hitDistance(Shooter.current(), model, sent[0], sent[1], launchSpeed(power));

        if (distance < 0.0D) {
            return false;
        }

        double sigma = spreadSafety.getValue().doubleValue();

        if (sigma <= 0.0D) {
            return true;
        }

        double margin = Math.min(model.halfWidth, model.halfHeight) + HITBOX_EXPAND - hitMargin.getValue().doubleValue();

        return margin >= sigma * SPREAD_SIGMA * distance;
    }

    private void resetTracking() {
        tracked = null;
        historySize = 0;
        pendingRelease = false;
    }

    private void track(EntityLivingBase entity) {
        if (entity != tracked) {
            tracked = entity;
            historySize = 0;
        }

        double x = entity.serverPosX / 32.0D;
        double y = entity.serverPosY / 32.0D;
        double z = entity.serverPosZ / 32.0D;

        if (historySize > 0) {
            double dx = x - historyX[historySize - 1];
            double dy = y - historyY[historySize - 1];
            double dz = z - historyZ[historySize - 1];

            if (dx * dx + dy * dy + dz * dz > TELEPORT_DISTANCE_SQ) {
                historySize = 0;
            }
        }

        if (historySize == HISTORY) {
            System.arraycopy(historyX, 1, historyX, 0, HISTORY - 1);
            System.arraycopy(historyY, 1, historyY, 0, HISTORY - 1);
            System.arraycopy(historyZ, 1, historyZ, 0, HISTORY - 1);
            historySize--;
        }

        historyX[historySize] = x;
        historyY[historySize] = y;
        historyZ[historySize] = z;
        historySize++;
    }

    private EntityLivingBase resolveTarget() {
        if (onlyKillAura.getValue()) {
            KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
            Entity entity = aura != null && aura.isEnabled() ? KillAuraModule.target : null;
            return entity instanceof EntityLivingBase living && isValidTarget(living) ? living : null;
        }

        EntityLivingBase best = null;
        double bestDistance = Double.MAX_VALUE;

        for (Entity entity : PlayerUtils.getNearestTargetList(maxRange.getValue())) {
            if (!(entity instanceof EntityLivingBase living) || !isValidTarget(living)) {
                continue;
            }

            double distance = mc.thePlayer.getDistanceToEntity(living);

            if (distance < bestDistance) {
                bestDistance = distance;
                best = living;
            }
        }

        return best;
    }

    private boolean isValidTarget(EntityLivingBase target) {
        if (target == null || target == mc.thePlayer || !target.isEntityAlive() || AntiBotModule.isBot(target)) {
            return false;
        }

        if (PlayerUtils.isFriend(target) || (!teammates.getValue() && PlayerUtils.isTeammate(target))) {
            return false;
        }

        double distance = mc.thePlayer.getDistanceToEntity(target);

        if (distance < minRange.getValue() || distance > maxRange.getValue()) {
            return false;
        }

        return throughWalls.getValue() || PlayerUtils.canSeeEntity(target);
    }

    private boolean isDrawingBow() {
        return isUsingBow();
    }

    private static final class Shooter {
        private final double x;
        private final double y;
        private final double z;

        private Shooter(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        private static Shooter current() {
            return new Shooter(mc.thePlayer.posX, mc.thePlayer.posY + mc.thePlayer.getEyeHeight(), mc.thePlayer.posZ);
        }

        private static Shooter predicted() {
            double x = mc.thePlayer.posX;
            double y = mc.thePlayer.posY;
            double z = mc.thePlayer.posZ;

            if (predictSelf.getValue()) {
                x += mc.thePlayer.posX - mc.thePlayer.lastTickPosX;
                z += mc.thePlayer.posZ - mc.thePlayer.lastTickPosZ;

                if (!mc.thePlayer.onGround) {
                    y += (mc.thePlayer.posY - mc.thePlayer.lastTickPosY - TARGET_GRAVITY) * TARGET_DRAG;
                }
            }

            return new Shooter(x, y + mc.thePlayer.getEyeHeight(), z);
        }
    }

    private static final class TargetModel {
        private final double[] pathX = new double[PATH_TICKS + 1];
        private final double[] pathY = new double[PATH_TICKS + 1];
        private final double[] pathZ = new double[PATH_TICKS + 1];
        private final AxisAlignedBB baseBox;
        private final double lag;
        private final double centerY;
        private final double halfWidth;
        private final double halfHeight;

        private TargetModel(Entity entity, double velocityX, double lastDeltaY, double velocityZ, double lag) {
            this.lag = lag;

            double x = (entity.serverPosX + 0.5D) / 32.0D;
            double y = (entity.serverPosY + 0.5D) / 32.0D;
            double z = (entity.serverPosZ + 0.5D) / 32.0D;

            this.baseBox = entity.getEntityBoundingBox().offset(x - entity.posX, y - entity.posY, z - entity.posZ);
            this.centerY = (baseBox.minY + baseBox.maxY) * 0.5D - y;
            this.halfWidth = Math.min(baseBox.maxX - baseBox.minX, baseBox.maxZ - baseBox.minZ) * 0.5D;
            this.halfHeight = (baseBox.maxY - baseBox.minY) * 0.5D;

            buildPath(entity, x, y, z, velocityX, (lastDeltaY - TARGET_GRAVITY) * TARGET_DRAG, velocityZ);
        }

        private static TargetModel of(Entity entity, double[] hx, double[] hy, double[] hz, int count, double lag) {
            double vx;
            double vz;
            double lastDy;

            if (count >= 2) {
                vx = (hx[count - 1] - hx[0]) / (count - 1);
                vz = (hz[count - 1] - hz[0]) / (count - 1);
                lastDy = hy[count - 1] - hy[count - 2];
            } else {
                vx = entity.posX - entity.lastTickPosX;
                vz = entity.posZ - entity.lastTickPosZ;
                lastDy = entity.posY - entity.lastTickPosY;
            }

            if (entity.onGround) {
                lastDy = 0.0D;
            }

            return new TargetModel(entity, vx, lastDy, vz, lag);
        }

        private void buildPath(Entity entity, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
            double motionX = velocityX;
            double motionY = velocityY;
            double motionZ = velocityZ;
            double currentX = x;
            double currentY = y;
            double currentZ = z;
            AxisAlignedBB box = baseBox;

            pathX[0] = x;
            pathY[0] = y;
            pathZ[0] = z;

            for (int tick = 1; tick <= PATH_TICKS; tick++) {
                box = box.offset(motionX, 0.0D, motionZ);

                List<AxisAlignedBB> colliders = mc.theWorld.getCollidingBoundingBoxes(entity, box.addCoord(0.0D, motionY, 0.0D));

                double moveY = motionY;

                for (AxisAlignedBB collider : colliders) {
                    moveY = collider.calculateYOffset(box, moveY);
                }

                box = box.offset(0.0D, moveY, 0.0D);

                if (moveY != motionY) {
                    motionY = 0.0D;
                }

                currentX += motionX;
                currentY += moveY;
                currentZ += motionZ;

                pathX[tick] = currentX;
                pathY[tick] = currentY;
                pathZ[tick] = currentZ;

                motionY = (motionY - TARGET_GRAVITY) * TARGET_DRAG;

                if (moveY == 0.0D && motionX == 0.0D && motionZ == 0.0D) {
                    for (int rest = tick + 1; rest <= PATH_TICKS; rest++) {
                        pathX[rest] = currentX;
                        pathY[rest] = currentY;
                        pathZ[rest] = currentZ;
                    }
                    return;
                }
            }
        }

        private void position(double tau, double[] out) {
            double clamped = Math.max(0.0D, Math.min(tau, PATH_TICKS));
            int index = (int) clamped;

            if (index >= PATH_TICKS) {
                out[0] = pathX[PATH_TICKS];
                out[1] = pathY[PATH_TICKS];
                out[2] = pathZ[PATH_TICKS];
                return;
            }

            double fraction = clamped - index;

            out[0] = pathX[index] + (pathX[index + 1] - pathX[index]) * fraction;
            out[1] = pathY[index] + (pathY[index + 1] - pathY[index]) * fraction;
            out[2] = pathZ[index] + (pathZ[index + 1] - pathZ[index]) * fraction;
        }

        private void center(double tau, double[] out) {
            position(tau, out);
            out[1] += centerY;
        }

        private AxisAlignedBB boxAt(double tau, double expand) {
            double[] p = new double[3];
            position(tau, p);

            return baseBox
                    .offset(p[0] - pathX[0], p[1] - pathY[0], p[2] - pathZ[0])
                    .expand(expand, expand, expand);
        }
    }
}