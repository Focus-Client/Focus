package unlegit.focus.modules.impl.ghost;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

public class AimAssistModule extends Module {

    public static final NumberSetting speed = number("Speed", 50.0, 2.0, 100.0, 2.0);
    public static final NumberSetting fov = number("FOV", 120.0, 20.0, 360.0, 5.0);
    public static final NumberSetting range = number("Range", 5.0, 3.0, 10.0, 0.1);
    public static final BoolSetting rotateYaw = bool("Rotate Yaw", true);
    public static final BoolSetting rotatePitch = bool("Rotate Pitch", true);
    public static final BoolSetting clickAim = bool("Click Aim", false);
    public static final BoolSetting teammates = bool("Teammates", false);
    public static final BoolSetting silentAim = bool("Silent Aim", false);
    public static final BoolSetting stopOnTarget = bool("Stop On Target", false);
    public static final BoolSetting stopWhenBreaking = bool("Stop When Breaking", false);
    public static final BoolSetting weaponOnly = bool("Weapon Only", true);

    public static EntityLivingBase target;

    private boolean silentActive;

    public AimAssistModule() {
        super("Aim Assist", "Smoothly aims at the closest valid target", ModuleCategory.GHOST);
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            target = null;
            return;
        }

        if (getSuffix() != speed.getValue().intValue() + "%") {
            setSuffix(speed.getValue().intValue() + "%");
        }

        if (!silentAim.getValue()) {
            if (silentActive) {
                clearSilent();
            }
            return;
        }

        float[] last = RotationComponent.lastRotations != null
                ? RotationComponent.lastRotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
        float[] rotation = aim(last[0], last[1]);

        if (rotation != null) {
            float yaw = rotateYaw.getValue() ? rotation[0] : mc.thePlayer.rotationYaw;
            float pitch = rotatePitch.getValue() ? rotation[1] : mc.thePlayer.rotationPitch;
            RotationComponent.setRotations(new float[]{yaw, pitch}, 10.0f, RotationComponent.MoveFix.SILENT);
            silentActive = true;
        } else if (silentActive) {
            clearSilent();
        }
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || silentAim.getValue()) {
            return;
        }

        float[] last = RotationComponent.lastRotations != null
                ? RotationComponent.lastRotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
        float[] rotation = aim(last[0], last[1]);

        if (rotation == null) {
            return;
        }

        if (rotateYaw.getValue()) {
            mc.thePlayer.rotationYaw = rotation[0];
        }
        if (rotatePitch.getValue()) {
            mc.thePlayer.rotationPitch = rotation[1];
        }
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

    private void reset() {
        target = null;
        if (silentActive) {
            clearSilent();
        }
    }

    private void clearSilent() {
        silentActive = false;
        if (mc.thePlayer != null) {
            RotationComponent.setRotations(
                    new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch},
                    10.0f,
                    RotationComponent.MoveFix.SILENT
            );
        }
    }

    private float[] aim(float lastYaw, float lastPitch) {
        if (mc.currentScreen != null || !mc.inGameHasFocus) {
            target = null;
            return null;
        }

        if (weaponOnly.getValue() && !holdingWeapon()) {
            target = null;
            return null;
        }

        if (clickAim.getValue() && !Mouse.isButtonDown(0)) {
            target = null;
            return null;
        }

        if (stopWhenBreaking.getValue() && mc.thePlayer.capabilities.allowEdit && Mouse.isButtonDown(0)) {
            float[] rotation = silentAim.getValue() && RotationComponent.rotations != null
                    ? RotationComponent.rotations
                    : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
            double reach = mc.playerController.extendedReach() ? 6.0 : 3.0;
            MovingObjectPosition hit = RayCastUtils.rayCast(rotation, reach);
            if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
                target = null;
                return null;
            }
        }

        target = findTarget();
        if (target == null) {
            return null;
        }

        if (stopOnTarget.getValue() && mc.objectMouseOver != null && mc.objectMouseOver.entityHit == target) {
            return null;
        }

        if (speed.getValue() == speed.getMax()) {
            return RotationUtils.applySensitivityPatch(
                    RotationUtils.getRotationsToEntity(target),
                    new float[]{lastYaw, lastPitch}
            );
        }

        float baseYaw = silentAim.getValue() ? lastYaw : mc.thePlayer.rotationYaw;
        float basePitch = silentAim.getValue() ? lastPitch : mc.thePlayer.rotationPitch;
        float[] to = RotationUtils.getRotationsToEntity(target);
        float dyaw = MathHelper.wrapAngleTo180_float(to[0] - baseYaw);
        float dpitch = to[1] - basePitch;
        double s = speed.getValue() / 100.0;
        double rate = 0.3 + 14.7 * (s * s);
        double ay = Math.abs(dyaw);
        double ap = Math.abs(dpitch);
        double near = Math.min(1.0, ay / Math.max(10.0, fov.getValue()));
        double step = rate * (0.3 + (double) (5 + (int) (3.0 * Math.random())) * near);
        double ky = ay / Math.max(1.0E-6, step);
        double kp = ap / Math.max(1.0E-6, step);
        double k = Math.max(1.0, Math.max(ky, kp));
        float my = (float) Math.copySign(Math.min(ay, ay / k), (double) dyaw);
        float mp = (float) Math.copySign(Math.min(ap, ap / k), (double) dpitch);
        float yaw = baseYaw + my;
        float pitch = MathHelper.clamp_float(basePitch + mp, -90.0f, 90.0f);
        return silentActive ? new float[]{yaw, pitch} : RotationUtils.applySensitivityPatch(new float[]{yaw, pitch}, new float[]{lastYaw, lastPitch});
    }

    private boolean holdingWeapon() {
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held == null) {
            return false;
        }
        return held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe;
    }

    private EntityLivingBase findTarget() {
        double halfFov = fov.getValue() / 2.0;
        double best = 999.0;
        EntityLivingBase found = null;

        for (Entity entity : PlayerUtils.getNearestTargetList(range.getValue(), teammates.getValue())) {
            if (!(entity instanceof EntityLivingBase living)) {
                continue;
            }

            double angle = Math.abs(MathHelper.wrapAngleTo180_double(yawTo(living.posX, living.posZ) - mc.thePlayer.rotationYaw));
            if (angle > halfFov) {
                continue;
            }
            if (best != 999.0 && angle >= best) {
                continue;
            }

            best = angle;
            found = living;
        }

        return found;
    }

    private float yawTo(double x, double z) {
        return (float) (-Math.toDegrees(Math.atan2(x - mc.thePlayer.posX, z - mc.thePlayer.posZ)));
    }
}
