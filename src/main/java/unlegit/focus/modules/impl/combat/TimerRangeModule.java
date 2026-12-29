package unlegit.focus.modules.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.client.TimeDelayEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.GameTimerUtils;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.SimulationUtils;

import java.io.IOException;

public class TimerRangeModule extends Module {

    private static final double HIT_REACH = 3.0;
    private static final int MAX_SIMULATION_TICKS = 240;
    private static final int MIN_SIMULATION_TICKS = 40;
    private static final int SIMULATION_MARGIN_TICKS = 32;

    public TimerRangeModule() {
        super("Timer Range", "Teleports to the player to give you reach", ModuleCategory.COMBAT);
    }

    public static final BoolSetting onlyKillAura = bool("Only Kill Aura", true);
    public static final NumberSetting range = number("Range", 4, 3.3, 8, 0.1);
    public static final NumberSetting baseTimer = number("Base Timer", 1, 0.1, 2, 0.05);
    public static final NumberSetting chargeTimer = number("Charge Timer", 0, 0, 1, 0.01);
    public static final NumberSetting delay = number("Delay", 200, 0, 3000, 50);
    public static final BoolSetting onlyOnGround = bool("Only On Ground", true);
    public static final BoolSetting debug = bool("Debug", false);

    private final TimerUtils delayTimer = new TimerUtils();
    private int balance = 0;
    private boolean executingTick = false;
    private boolean pendingPreAttack = false;
    private EntityLivingBase target;

    @Override
    public String getSuffix() {
        return String.valueOf(range.getValue());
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

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
    }

    @EventLink
    public void onTick(TickEvent event) {
        balance++;

        if (pendingPreAttack && !executingTick) {
            pendingPreAttack = false;
            tryAttackPre();
        }
    }

    @EventLink
    public void onTimeDelay(TimeDelayEvent event) {
        balance--;

        if (executingTick) {
            return;
        }

        if (!canWork()) {
            resetTimerIdle();
            return;
        }

        float baseSpeed = baseTimer.getValue().floatValue();

        if (isClose(target)) {
            setTimerSpeed(baseSpeed);
            return;
        }

        int ticksToReach = getTicks();
        if (ticksToReach <= 0) {
            return;
        }

        int targetBalance = -ticksToReach;
        if (balance == targetBalance) {
            setTimerSpeed(baseSpeed);

            if (isClose(target) && mc.thePlayer.hurtTime == 0) {
                return;
            }

            delayTimer.reset();
            runTicksUntilHit(ticksToReach);
            return;
        }

        if (delayTimer.hasTimeElapsed(delay.getValue(), false)) {
            chargeReleaseIdlePre(targetBalance);
        }
    }

    private void tryAttackPre() {
        if (target == null || mc.thePlayer == null) {
            return;
        }
        if (isClose(target)) {
            if (debug.getValue()) {
                Focus.Logger.chatLog("Timer Range > pre hit on target");
            }
            mc.clickMouse();
        }
    }

    private void runTicksUntilHit(int maxSteps) {
        if (maxSteps <= 0 || executingTick) {
            return;
        }

        executingTick = true;
        try {
            for (int i = 0; i < maxSteps; i++) {
                if (target == null || mc.thePlayer == null) {
                    break;
                }

                if (isClose(target)) {
                    pendingPreAttack = true;
                    break;
                }

                try {
                    mc.runTick();
                } catch (IOException ignored) {
                }

                if (isClose(target)) {
                    pendingPreAttack = true;
                    break;
                }
            }
        } finally {
            executingTick = false;
        }

        if (pendingPreAttack) {
            pendingPreAttack = false;
            tryAttackPre();
        }
    }

    private boolean canWork() {
        float baseSpeed = baseTimer.getValue().floatValue();
        if (mc.thePlayer == null || mc.theWorld == null) {
            target = null;
            setTimerSpeed(baseSpeed);
            return false;
        }

        EntityLivingBase resolved = resolveTarget();
        if (resolved == null) {
            target = null;
            setTimerSpeed(baseSpeed);
            return false;
        }

        double currentReach = PlayerUtils.reachDistance(resolved);
        if (currentReach > range.getValue()) {
            target = null;
            setTimerSpeed(baseSpeed);
            return false;
        }

        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        ScaffoldModule scaffold = Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);
        boolean auraEnabled = aura != null && aura.isEnabled();
        boolean scaffoldEnabled = scaffold != null && scaffold.isEnabled();

        if ((!auraEnabled && onlyKillAura.getValue())
                || scaffoldEnabled
                || mc.thePlayer.ticksExisted < 10
                || (onlyOnGround.getValue() && !mc.thePlayer.onGround)
                || mc.thePlayer.isInWeb
                || mc.thePlayer.isInLava()
                || mc.thePlayer.isInWater()
                || mc.thePlayer.isCollidedHorizontally
                || !mc.gameSettings.keyBindForward.isKeyDown()
                || mc.gameSettings.keyBindSneak.isKeyDown()
                || mc.thePlayer.hurtTime > 0) {
            target = null;
            setTimerSpeed(baseSpeed);
            return false;
        }

        target = resolved;
        return true;
    }

    private EntityLivingBase resolveTarget() {
        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);

        if (aura != null && aura.isEnabled() && KillAuraModule.target != null) {
            return KillAuraModule.target;
        }

        Entity nearest = PlayerUtils.getNearestTarget(range.getValue(), false);
        return nearest instanceof EntityLivingBase living ? living : null;
    }

    private void chargeReleaseIdlePre(int minBalance) {
        if (minBalance == Integer.MIN_VALUE) {
            return;
        }

        if (balance > minBalance) {
            GameTimerUtils.set(chargeTimer.getValue().floatValue());
            mc.fakeTimer.timerSpeed = 1.0f;
        } else if (balance < minBalance && !executingTick) {
            executingTick = true;
            try {
                mc.runTick();
            } catch (IOException ignored) {
            } finally {
                executingTick = false;
            }
        }
    }

    private void chargeReleaseIdlePost(int minBalance) {
        if (minBalance == Integer.MIN_VALUE) {
            return;
        }

        if (balance > minBalance) {
            GameTimerUtils.set(chargeTimer.getValue().floatValue());
            mc.fakeTimer.timerSpeed = 1.0f;
        } else if (balance < minBalance) {
            setTimerSpeed(baseTimer.getValue().floatValue());
            balance = 0;
        }
    }

    private int getTicks() {
        EntityLivingBase currentTarget = target;
        if (currentTarget == null || mc.thePlayer == null) {
            return 0;
        }

        SimulationUtils simPlayer = SimulationUtils.fromClientPlayer(mc.thePlayer.movementInput);
        simPlayer.rotationYaw = RotationComponent.isActive()
                ? RotationComponent.rotations[0]
                : mc.thePlayer.rotationYaw;

        int maxIter = Math.min(MAX_SIMULATION_TICKS, Math.max(MIN_SIMULATION_TICKS, getEstimatedTicks(currentTarget) + SIMULATION_MARGIN_TICKS));

        SimulationUtils.enterSpeculativeMovement();
        try {
            for (int i = 1; i < maxIter; i++) {
                simPlayer.tick();

                if (distanceToBox(simPlayer.posX, simPlayer.posY, simPlayer.posZ, currentTarget) <= HIT_REACH) {
                    return i;
                }
            }
        } finally {
            SimulationUtils.leaveSpeculativeMovement();
        }

        return 0;
    }

    private double distanceToBox(double x, double y, double z, Entity entity) {
        Vec3 eyes = new Vec3(x, y + mc.thePlayer.getEyeHeight(), z);
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double ex = MathHelper.clamp_double(eyes.xCoord, box.minX, box.maxX);
        double ey = MathHelper.clamp_double(eyes.yCoord, box.minY, box.maxY);
        double ez = MathHelper.clamp_double(eyes.zCoord, box.minZ, box.maxZ);
        double dx = ex - eyes.xCoord;
        double dy = ey - eyes.yCoord;
        double dz = ez - eyes.zCoord;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private boolean isClose(EntityLivingBase currentTarget) {
        return currentTarget != null && PlayerUtils.reachDistance(currentTarget) <= HIT_REACH;
    }

    private void setTimerSpeed(float value) {
        GameTimerUtils.set(value);
        mc.fakeTimer.timerSpeed = value;
    }

    private void reset() {
        balance = 0;
        executingTick = false;
        pendingPreAttack = false;
        target = null;
        GameTimerUtils.reset();
        mc.fakeTimer.timerSpeed = 1.0f;
    }

    private void resetTimerIdle() {
        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        boolean auraActive = aura != null && aura.isEnabled();

        float idleSpeed = (auraActive || !onlyKillAura.getValue())
                ? baseTimer.getValue().floatValue()
                : 1.0f;

        setTimerSpeed(idleSpeed);
        balance = 0;
    }

    private int getEstimatedTicks(EntityLivingBase currentTarget) {
        if (currentTarget == null) {
            return 0;
        }
        double speed = Math.max(0.05, MoveUtils.getBaseMoveSpeed());
        double reach = PlayerUtils.reachDistance(currentTarget);
        double distExtra = Math.max(0.0, reach - HIT_REACH);
        double rangeExtra = Math.max(0.0, range.getValue() - HIT_REACH);
        int byDistance = (int) Math.floor(distExtra / speed * HIT_REACH);
        int byRange = (int) Math.floor(rangeExtra / speed * HIT_REACH);
        return Math.max(0, Math.min(byDistance, byRange));
    }
}