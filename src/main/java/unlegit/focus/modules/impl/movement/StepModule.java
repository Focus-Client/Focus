package unlegit.focus.modules.impl.movement;

import net.minecraft.block.BlockAir;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.BlockPos;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class StepModule extends Module {
    public StepModule() {
        super("Step", "Allows you to step up blocks", ModuleCategory.MOVEMENT);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.STEP_HEIGHT);
    public static final NumberSetting height = number("Height", 1, 1, 10, 0.1, () -> mode.getValue() == Mode.STEP_HEIGHT);
    public static final NumberSetting ncpHeight = number("NCP Height", 1, 1, 2.5, 0.1, () -> mode.getValue() == Mode.NCP);
    public static final NumberSetting ncpTimer = number("NCP Timer", 0.5, 0.1, 1, 0.1, () -> mode.getValue() == Mode.NCP);
    public static final BoolSetting ncpReverse = bool("NCP Reverse", false, () -> mode.getValue() == Mode.NCP);

    private static final double[] STEP_2_0 = {0.425, 0.821, 0.699, 0.599, 1.022, 1.372, 1.652, 1.869, 2.019, 1.919};
    private static final double[] STEP_1_9 = {0.425, 0.821, 0.699, 0.599, 1.022, 1.372, 1.652, 1.869};
    private static final double[] STEP_1_5 = {0.425, 0.821, 0.699, 0.599, 1.022, 1.372, 1.652};
    private static final double[] STEP_1_0 = {0.42, 0.7532, 1.01, 1.093, 1.015};
    private static final double[] STEP_0_9 = {0.42, 0.7532};
    private static final double[] STEP_0_7 = {0.39, 0.6938};

    private boolean timerModified;
    private int ticksSinceTeleport = 1000;

    public enum Mode {
        STEP_HEIGHT("Step Height"),
        NCP("NCP"),
        VULCAN("Vulcan");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            ticksSinceTeleport = 0;
        }
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        ticksSinceTeleport++;

        if (timerModified) {
            mc.timer.timerSpeed = 1.0F;
            timerModified = false;
        }

        if (mc.thePlayer.onGround && !PlayerUtils.inLiquid() && mc.thePlayer.isCollidedHorizontally) {
            switch (mode.getValue()) {
                case NCP:
                    stepNcp(height.getValue().doubleValue());
                    break;
                case VULCAN:
                    stepVulcan(height.getValue().doubleValue());
                    break;
            }
        }

        switch (mode.getValue()) {
            case STEP_HEIGHT:
                if (mc.thePlayer.onGround && !PlayerUtils.inLiquid()) {
                    mc.thePlayer.stepHeight = height.getValue().floatValue();
                }
                break;
            case NCP:
                if (mc.thePlayer.onGround && !PlayerUtils.inLiquid()) {
                    mc.thePlayer.stepHeight = ncpHeight.getValue().floatValue();
                } else {
                    mc.thePlayer.stepHeight = 0.6F;
                }

                if (ncpReverse.getValue() && !PlayerUtils.inLiquid() && !isAirBelow(ncpHeight.getValue().intValue() + 1)) {
                    for (int i = 1; i < ncpHeight.getValue().intValue() + 1; i++) {
                        mc.thePlayer.motionY -= i;
                    }
                }
                break;
            case VULCAN:
                mc.thePlayer.stepHeight = ticksSinceTeleport > 11 ? 1.0F : 0.6F;
                break;
        }
    }

    private void stepNcp(double stepHeight) {
        if (!mc.thePlayer.onGround || PlayerUtils.inLiquid() || stepHeight <= 0.6) return;

        double[] offsets;

        if (stepHeight > 2.019) {
            offsets = STEP_2_0;
        } else if (stepHeight > 1.869) {
            offsets = STEP_1_9;
        } else if (stepHeight > 1.5) {
            offsets = STEP_1_5;
        } else if (stepHeight > 1.015) {
            offsets = STEP_1_0;
        } else if (stepHeight > 0.875) {
            offsets = STEP_0_9;
        } else {
            offsets = STEP_0_7;
        }

        mc.timer.timerSpeed = ncpTimer.getValue().floatValue();
        timerModified = true;

        for (double offset : offsets) {
            PacketUtils.sendPacket(new C03PacketPlayer.C04PacketPlayerPosition(
                    mc.thePlayer.posX,
                    mc.thePlayer.posY + offset + Math.random() / 2000.0,
                    mc.thePlayer.posZ,
                    false
            ));
        }
    }

    private void stepVulcan(double stepHeight) {
        if (stepHeight <= 0.6) return;

        mc.timer.timerSpeed = 0.5F;
        timerModified = true;

        PacketUtils.sendPacket(new C03PacketPlayer.C04PacketPlayerPosition(
                mc.thePlayer.posX,
                mc.thePlayer.posY + 0.5,
                mc.thePlayer.posZ,
                true
        ));
    }

    private boolean isAirBelow(int distance) {
        BlockPos pos = new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY - distance, mc.thePlayer.posZ);
        return mc.theWorld.getBlockState(pos).getBlock() instanceof BlockAir;
    }

    @Override
    public void onEnable() {
        ticksSinceTeleport = 1000;
        timerModified = false;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (mc.thePlayer != null) {
            mc.thePlayer.stepHeight = 0.6F;
        }
        if (timerModified && mc.timer != null) {
            mc.timer.timerSpeed = 1.0F;
        }
        timerModified = false;
        super.onDisable();
    }
}