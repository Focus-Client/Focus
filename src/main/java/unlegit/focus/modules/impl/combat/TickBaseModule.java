package unlegit.focus.modules.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TimeManipulateEvent;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;
import unlegit.focus.utilities.impl.player.SimulationUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class TickBaseModule extends Module {

    private static final float MS_PER_TICK = 1000.0f / 20.0f;
    private static final double BEHIND_DOT_THRESHOLD = -0.08;
    private static final double MAX_TRACK_DISTANCE = 10.0;

    public TickBaseModule() {
        super("Tick Base", "Manipulates game ticks for combat advantage", ModuleCategory.COMBAT);
    }

    public enum Mode {
        PAST("Past"),
        ADAPTIVE("Adaptive");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.PAST);
    public static final NumberSetting delay = number("Delay", 50, 0, 1000, 50);
    public static final NumberSetting minRange = number("Min Range", 3.0, 0.1, 7.0, 0.1);
    public static final NumberSetting maxRange = number("Max Range", 6.0, 0.1, 7.0, 0.1);
    public static final NumberSetting maxTick = number("Ticks", 4, 1, 20, 1);
    public static final NumberSetting chance = number("Chance", 100, 1, 100, 1);
    public static final BoolSetting auraOnly = bool("Aura Only", true);
    public static final BoolSetting fovCheck = bool("FOV Check", true);
    public static final BoolSetting hurtCheck = bool("Hurt Check", true);

    private final TimerUtils timer = new TimerUtils();
    private final List<SimulationProcess> simulationProcesses = new ArrayList<>();
    private int skippedTick = 0;
    private long shifted = 0L;
    private long previousTime = 0L;
    private boolean hasPreviousTime = false;
    private EntityPlayer target;

    @Override
    public String getSuffix() {
        return mode.getName();
    }

    @Override
    public void onEnable() {
        resetState();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        resetState();
        super.onDisable();
    }

    private void resetState() {
        shifted = 0L;
        previousTime = 0L;
        hasPreviousTime = false;
        skippedTick = 0;
        target = null;
        simulationProcesses.clear();
    }

    private boolean isScaffoldActive() {
        ScaffoldModule scaffold = Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);
        return scaffold != null && scaffold.isEnabled();
    }

    private EntityPlayer findTarget() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return null;
        }

        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        boolean auraActive = aura != null && aura.isEnabled();

        if (auraOnly.getValue()) {
            if (!auraActive || KillAuraModule.target == null) {
                return null;
            }
            return KillAuraModule.target instanceof EntityPlayer player ? player : null;
        }

        double searchRange = Math.max(maxRange.getValue() + 3.0, MAX_TRACK_DISTANCE);
        Entity ent = PlayerUtils.getNearestTarget(searchRange, false);
        return ent instanceof EntityPlayer player ? player : null;
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        target = findTarget();
    }

    @EventLink
    public void onTimeManipulate(TimeManipulateEvent event) {
        Mode currentMode = mode.getValue();
        if (currentMode != Mode.PAST && currentMode != Mode.ADAPTIVE) {
            return;
        }

        long currentTime = event.getTime();
        if (!hasPreviousTime) {
            previousTime = currentTime;
            hasPreviousTime = true;
            event.setTime(currentTime - shifted);
            return;
        }

        long deltaTime = Math.max(0L, currentTime - previousTime);
        previousTime = currentTime;

        if (mc.thePlayer == null
                || mc.theWorld == null
                || simulationProcesses.isEmpty()
                || (hurtCheck.getValue() && mc.thePlayer.hurtTime != 0)) {
            target = null;
            shifted = 0L;
            return;
        }

        EntityPlayer activeTarget = target != null ? target : findTarget();
        target = activeTarget;
        if (activeTarget == null) {
            shifted = 0L;
            return;
        }

        if (auraOnly.getValue() && KillAuraModule.target == null) {
            shifted = 0L;
            return;
        }

        if (canStart(activeTarget) && timer.hasTimeElapsed(delay.getValue(), false)) {
            shifted += deltaTime;
        }

        float maxShiftMs = maxTick.getValue().intValue() * MS_PER_TICK;
        if (shifted >= maxShiftMs) {
            shifted = 0L;
            timer.reset();
        }

        event.setTime(currentTime - shifted);
    }

    @EventLink
    public void onMove(MoveEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            simulationProcesses.clear();
            return;
        }

        EntityPlayer currentTarget = findTarget();
        if (isScaffoldActive() || currentTarget == null || currentTarget.getDistanceToEntity(mc.thePlayer) > MAX_TRACK_DISTANCE) {
            simulationProcesses.clear();
            return;
        }

        int targetTicks = Math.max(1, maxTick.getValue().intValue());
        simulationProcesses.clear();

        SimulationUtils simulationUtils = SimulationUtils.fromClientPlayer(mc.thePlayer.movementInput);
        simulationUtils.rotationYaw = RotationComponent.isActive()
                ? RotationComponent.rotations[0]
                : mc.thePlayer.rotationYaw;

        SimulationUtils.enterSpeculativeMovement();
        try {
            for (int i = 0; i < targetTicks; i++) {
                simulationUtils.tick();
                simulationProcesses.add(new SimulationProcess(
                        simulationUtils.getPos(),
                        simulationUtils.isCollidedHorizontally,
                        simulationUtils.onGround
                ));
            }
        } finally {
            SimulationUtils.leaveSpeculativeMovement();
        }
    }

    private boolean canStart(EntityPlayer currentTarget) {
        if (currentTarget == null || simulationProcesses.isEmpty() || isScaffoldActive()) {
            return false;
        }

        double chanceValue = chance.getValue();
        if (chanceValue < 100.0 && ThreadLocalRandom.current().nextDouble(100.0) > chanceValue) {
            return false;
        }

        int configuredTicks = Math.max(1, maxTick.getValue().intValue());
        int selectedIndex = configuredTicks - 1;
        Mode currentMode = mode.getValue();

        if (currentMode == Mode.ADAPTIVE) {
            int adaptiveIndex = getBestAdaptiveTickIndex(currentTarget, configuredTicks);
            if (adaptiveIndex < 0) {
                skippedTick = 0;
                return false;
            }
            selectedIndex = adaptiveIndex;
            skippedTick = adaptiveIndex + 1;
        } else {
            if (simulationProcesses.size() < configuredTicks) {
                return false;
            }
            skippedTick = 0;
        }

        SimulationProcess selectedProcess = simulationProcesses.get(selectedIndex);
        if (selectedProcess.isCollidedHorizontally) {
            return false;
        }

        Vec3 predictedPos = selectedProcess.position;
        Vec3 targetPos = currentTarget.getPositionVector();
        double predictedDist = predictedPos.distanceTo(targetPos);

        if (predictedDist < minRange.getValue() || predictedDist > maxRange.getValue()) {
            return false;
        }

        if (currentMode == Mode.PAST) {
            double currentDist = mc.thePlayer.getPositionVector().distanceTo(targetPos);
            if (predictedDist >= currentDist) {
                return false;
            }
        } else if (!isBehindTarget(predictedPos, currentTarget)) {
            return false;
        }

        if (!mc.thePlayer.canEntityBeSeen(currentTarget)) {
            return false;
        }

        if (fovCheck.getValue()) {
            float[] playerToTargetRots = RotationUtils.getRotationsToEntity(currentTarget);
            float playerYawToTarget = Math.abs(MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw - playerToTargetRots[0]));
            boolean playerCanAim = playerYawToTarget <= 80.0f;

            float[] targetToPlayerRots = RotationUtils.getRotationsToVector(
                    currentTarget.getPositionEyes(1.0f),
                    mc.thePlayer.getPositionEyes(1.0f)
            );
            float targetYawToPlayer = Math.abs(MathHelper.wrapAngleTo180_float(currentTarget.rotationYaw - targetToPlayerRots[0]));
            boolean targetFacingPlayer = targetYawToPlayer <= 105.0f;

            boolean rotationCheck = (currentMode == Mode.ADAPTIVE || playerCanAim) && targetFacingPlayer;
            if (!rotationCheck) {
                return false;
            }
        }

        return true;
    }

    private int getBestAdaptiveTickIndex(EntityPlayer currentTarget, int configuredTicks) {
        int limit = Math.min(simulationProcesses.size(), configuredTicks);
        if (limit <= 0) {
            return -1;
        }

        Vec3 targetPos = currentTarget.getPositionVector();
        double currentDist = mc.thePlayer.getPositionVector().distanceTo(targetPos);
        double minR = minRange.getValue();
        double maxR = maxRange.getValue();

        int bestIndex = -1;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < limit; i++) {
            SimulationProcess process = simulationProcesses.get(i);
            if (process.isCollidedHorizontally) {
                continue;
            }

            Vec3 predictedPos = process.position;
            double predictedDist = predictedPos.distanceTo(targetPos);
            if (predictedDist < minR || predictedDist > maxR || predictedDist >= currentDist) {
                continue;
            }

            double behindDot = getBehindDot(predictedPos, currentTarget);
            if (behindDot >= BEHIND_DOT_THRESHOLD) {
                continue;
            }

            double score = (-behindDot) * 10.0 - (i * 0.35);
            if (score > bestScore) {
                bestScore = score;
                bestIndex = i;
            }
        }

        return bestIndex;
    }

    private boolean isBehindTarget(Vec3 predictedPos, EntityPlayer targetPlayer) {
        return getBehindDot(predictedPos, targetPlayer) < BEHIND_DOT_THRESHOLD;
    }

    private double getBehindDot(Vec3 predictedPos, EntityPlayer targetPlayer) {
        Vec3 delta = predictedPos.subtract(targetPlayer.getPositionVector());
        double lenSq = delta.xCoord * delta.xCoord + delta.yCoord * delta.yCoord + delta.zCoord * delta.zCoord;
        if (lenSq < 1.0e-8) {
            return 0.0;
        }
        double invLen = 1.0 / Math.sqrt(lenSq);
        Vec3 toPredicted = new Vec3(delta.xCoord * invLen, delta.yCoord * invLen, delta.zCoord * invLen);

        double targetYawRad = Math.toRadians(targetPlayer.rotationYaw);
        Vec3 targetForward = new Vec3(-Math.sin(targetYawRad), 0.0, Math.cos(targetYawRad));
        return targetForward.dotProduct(toPredicted);
    }

    public record SimulationProcess(Vec3 position, boolean isCollidedHorizontally, boolean onGround) {
    }
}