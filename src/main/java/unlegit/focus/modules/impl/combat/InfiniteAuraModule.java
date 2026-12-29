package unlegit.focus.modules.impl.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.math.PathFindingUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;

import java.util.Collections;
import java.util.List;

public class InfiniteAuraModule extends Module {

    public InfiniteAuraModule() {
        super("Infinite Aura", "Automatically attacks entities around you at infinite reach", ModuleCategory.COMBAT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.SINGLE);
    public static final NumberSetting range = number("Range", 32, 3, 100, 0.1);
    public static final NumberSetting cps = number("CPS", 2, 1, 20, 1);
    public static final BoolSetting teammates = bool("Teammates", false);
    public static final BoolSetting renderPath = bool("Render Path", true);

    public enum Mode {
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

    private final TimerUtils clickStopWatch = new TimerUtils();
    private List<Vec3> path;
    public EntityLivingBase target;
    private long nextSwing;

    @Override
    public void onDisable() {
        target = null;
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        if (PlayerUtils.getNearestTargetList(range.getValue().floatValue(), teammates.getValue()).isEmpty()) {
            target = null;
            return;
        }

        target = (EntityLivingBase) PlayerUtils.getNearestTargetList(range.getValue().floatValue(), teammates.getValue()).getFirst();

        if (target == null || mc.thePlayer.isDead) {
            return;
        }

        this.doAttack(PlayerUtils.getNearestTargetList(range.getValue().floatValue(), teammates.getValue()));
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (!renderPath.getValue() || path == null || target == null) {
            return;
        }

        Vec3 lastVector = null;

        for (final Vec3 vector : path) {
            if (lastVector != null) {
                Render3DUtils.drawLine(lastVector.xCoord, lastVector.yCoord + 0.01, lastVector.zCoord, vector.xCoord, vector.yCoord + 0.01, vector.zCoord, ColorUtils.getColor().getRGB(), 1);
            }
            lastVector = vector;
        }
    }

    private void doAttack(final List<Entity> targets) {
        if (clickStopWatch.hasTimeElapsed(this.nextSwing) && target != null && !mc.gameSettings.keyBindAttack.isKeyDown() && !mc.gameSettings.keyBindUseItem.isKeyDown()) {
            final long clicks = cps.getValue().intValue();
            this.nextSwing = 1000 / clicks;

            final double range = this.range.getValue();

            switch (this.mode.getValue()) {
                case SINGLE: {
                    if (mc.thePlayer.getDistanceToEntity(target) <= range) {
                        this.attack(target);
                    }
                    break;
                }

                case MULTI: {
                    targets.removeIf(target -> mc.thePlayer.getDistanceToEntity(target) > range);

                    if (!targets.isEmpty()) {
                        targets.forEach(this::attack);
                    }
                    break;
                }
            }

            this.clickStopWatch.reset();
        }
    }

    private void attack(Entity target) {
        mc.playerController.syncCurrentPlayItem();

        final AttackEvent event = new AttackEvent((EntityLivingBase) target);
        Focus.INSTANCE.getEventBus().post(event);

        if (event.isCancelled()) {
            return;
        }

        target = event.target;

        path = PathFindingUtils.computePath(new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ), new Vec3(target.posX, target.posY, target.posZ), true);

        if (path == null) {
            return;
        }

        for (final Vec3 vector : path) {
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C04PacketPlayerPosition(vector.xCoord, vector.yCoord, vector.zCoord, true));
        }

        mc.thePlayer.swingItem();
        PacketUtils.sendSilentPacket(new C02PacketUseEntity(target, C02PacketUseEntity.Action.ATTACK));


        Collections.reverse(path);

        for (final Vec3 vector : path) {
            PacketUtils.sendSilentPacket(new C03PacketPlayer.C04PacketPlayerPosition(vector.xCoord, vector.yCoord, vector.zCoord, true));
        }

        if (Focus.INSTANCE.getModuleManager().getModule(CriticalsModule.class).isEnabled() || mc.thePlayer.fallDistance > 0 && !mc.thePlayer.onGround && !mc.thePlayer.isOnLadder() && !mc.thePlayer.isInWater() && !mc.thePlayer.isPotionActive(Potion.blindness) && mc.thePlayer.ridingEntity == null) {
            mc.thePlayer.onCriticalHit(target);
        }
    }
}
