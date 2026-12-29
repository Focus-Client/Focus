package unlegit.focus.modules.impl.movement.speed;

import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.JumpEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.modules.impl.movement.FlightModule;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.movement.WaterWalkModule;
import unlegit.focus.modules.impl.movement.speed.impl.ncp.*;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.GameTimerUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class NcpSpeedMode extends SpeedMode {

    public enum NcpMode {
        LOW_HOP("Low Hop", new NcpLowHopMode()),
        FAST_HOP("Fast Hop", new NcpFastHopMode()),
        OLD_HOP("Old Hop", new NcpOldHopMode()),
        TICK_7("7 Tick", new Ncp7TickMode()),
        B_HOP("BHop", new NcpBHopMode()),
        FB_HOP("FBHop", new NcpFBHopMode()),
        MAX("Max", new NcpMaxMode());

        private final String string;
        private final NcpSubMode instance;

        NcpMode(String string, NcpSubMode instance) {
            this.string = string;
            this.instance = instance;
        }

        public String toString() {
            return this.string;
        }

        public NcpSubMode instance() {
            return this.instance;
        }
    }

    private boolean active;
    private NcpMode currentMode;
    private NcpSubMode current;
    private int movingTicks;

    private void ensure() {
        NcpMode selected = SpeedModule.ncpMode.getValue();
        boolean changed = !active || current == null || selected != currentMode;

        if (!changed) {
            return;
        }

        if (current != null) {
            current.onDisable();
        }

        if (!SpeedModule.rewoundFlightActive()) {
            GameTimerUtils.set(1.0F);
        }

        if (!active) {
            movingTicks = 0;
            active = true;
        }

        currentMode = selected;
        current = selected.instance();
        current.movingTicks = movingTicks;
        current.reset();
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        ensure();

        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) {
            if (!SpeedModule.rewoundFlightActive()) {
                GameTimerUtils.set(1.0F);
            }
            return;
        }

        if (Focus.INSTANCE.getModuleManager().getModule(WaterWalkModule.class).isEnabled() && PlayerUtils.onLiquid()) {
            return;
        }

        if (Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) {
            if (!MoveUtils.isMoving()) return;

            MoveUtils.strafe();

            if (canAutoJump()) mc.thePlayer.jump();
            return;
        }

        if (MoveUtils.isMoving()) {
            if (canAutoJump()) mc.thePlayer.jump();
            movingTicks++;
        } else {
            movingTicks = 0;
        }

        current.movingTicks = movingTicks;
        current.onStrafe(event);
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        ensure();

        if (Focus.INSTANCE.getModuleManager().getModule(FlightModule.class).isEnabled()) return;
        if (Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) return;

        current.onPreMotion(event);
    }

    @EventLink
    public void onJump(JumpEvent event) {
        if (mc.thePlayer == null) return;

        ensure();
        current.onJump(event);
    }

    @Override
    public void onDisable() {
        super.onDisable();

        if (current != null) {
            current.onDisable();
        }

        active = false;
        current = null;
        currentMode = null;
        movingTicks = 0;

        if (!SpeedModule.rewoundFlightActive()) {
            GameTimerUtils.set(1.0F);
        }
    }
}
