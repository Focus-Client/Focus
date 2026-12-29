package unlegit.focus.modules.impl.combat;

import net.minecraft.entity.Entity;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PostMotionEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.components.impl.BlinkComponent;
import unlegit.focus.components.impl.LagComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;

// we are so tuff
public class LagRangeModule extends Module {

    public LagRangeModule() {
        super("Lag Range", "Uses lag to gain a reach advantage against opponents", ModuleCategory.COMBAT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.LAG);
    public static final NumberSetting minRange = number("Min Range", 3.5, 1.0, 6, 0.1);
    public static final NumberSetting maxRange = number("Max Range", 4.2, 1.0, 6, 0.1);
    public static final NumberSetting minDelay = number("Min Delay", 50.0, 0.0, 5000.0, 10.0, () -> mode.getValue() == Mode.LAG);
    public static final NumberSetting maxDelay = number("Max Delay", 200.0, 0.0, 5000.0, 10.0, () -> mode.getValue() == Mode.LAG);
    public static final BoolSetting clientPacketsOnly = bool("Client Packets Only", true);
    public static final BoolSetting onlyWithKillAura = bool("Only With Kill Aura", true);
    public static final BoolSetting teammates = bool("Teammates", false);
    public static final BoolSetting renderLagPos = bool("Render Lag Pos", true);

    public enum Mode {
        LAG("Lag"),
        BLINK("Blink");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    private boolean lagging = false;
    private Mode activeMode = Mode.LAG;
    private double blinkedX, blinkedY, blinkedZ;
    private long lagStartTime = 0;
    private int currentLagDuration = 0;

    @EventLink
    public void onWorldLoad(WorldJoinEvent event) {
        if (lagging) {
            disableLag();
        }
    }

    @EventLink
    public void onPostMotion(PostMotionEvent event) {
        if (getSuffix() != String.valueOf(maxDelay.getValue().intValue()))
            setSuffix(String.valueOf(maxDelay.getValue().intValue()));

        if (!MoveUtils.isMoving()) {
            if (lagging) disableLag();
            return;
        }

        Entity target = null;

        if (onlyWithKillAura.getValue()) {
            if (Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class).isEnabled()) {
                target = KillAuraModule.target;
            }
        } else {
            target = PlayerUtils.getNearestTarget(maxRange.getValue().floatValue(), teammates.getValue());
        }

        if (target == null) {
            if (lagging) disableLag();
            return;
        }

        double distance = mc.thePlayer.getDistanceToEntity(target);

        if (lagging) {
            if (activeMode == Mode.LAG) {
                if (System.currentTimeMillis() - lagStartTime >= currentLagDuration) {
                    disableLag();
                }
            } else {
                if (distance > maxRange.getValue() || distance <= minRange.getValue()) {
                    disableLag();
                }
            }
            return;
        }

        if (distance <= maxRange.getValue() && distance > minRange.getValue()) {
            lagging = true;
            activeMode = mode.getValue();
            lagStartTime = System.currentTimeMillis();

            int min = minDelay.getValue().intValue();
            int max = Math.max(min, maxDelay.getValue().intValue());
            currentLagDuration = (int) MathUtils.getRandom(min, max);

            if (activeMode == Mode.LAG) {
                LagComponent.enable(currentLagDuration, clientPacketsOnly.getValue());
            } else {
                blinkedX = mc.thePlayer.posX;
                blinkedY = mc.thePlayer.posY;
                blinkedZ = mc.thePlayer.posZ;
                BlinkComponent.enable(clientPacketsOnly.getValue());
            }
        }
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (!renderLagPos.getValue() || mc.gameSettings.thirdPersonView == 0) return;

        Mode renderMode = lagging ? activeMode : mode.getValue();

        if (renderMode == Mode.LAG) {
            LagComponent.renderLaggedPosition();
        } else if (lagging) {
            double x = blinkedX - mc.getRenderManager().viewerPosX;
            double y = blinkedY - mc.getRenderManager().viewerPosY;
            double z = blinkedZ - mc.getRenderManager().viewerPosZ;
            Render3DUtils.renderPlayerPosition(x, y, z);
        }
    }

    private void disableLag() {
        if (activeMode == Mode.LAG) {
            LagComponent.disable();
        } else {
            BlinkComponent.disable();
        }

        lagging = false;
    }

    @Override
    public void onDisable() {
        super.onDisable();
        if (lagging) {
            disableLag();
        }
    }
}