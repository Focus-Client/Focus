package unlegit.focus.modules.impl.movement;

import net.minecraft.init.Items;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.components.impl.LagComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.player.InventoryUtils;
import unlegit.focus.utilities.impl.player.MoveUtils;

public class LongJumpModule extends Module {

    public LongJumpModule() {
        super("Long Jump", "Allows you to jump long distances", ModuleCategory.MOVEMENT);
    }

    public static final BoolSetting fireballToggle = bool("Fireball", true);
    public static final ModeSetting<FireballMode> fireballMode = mode("Fireball Mode", FireballMode.LEGIT, () -> fireballToggle.getValue());
    public static final ModeSetting<Mode> mode = mode("Mode", Mode.NCP, () -> !fireballToggle.getValue());
    public static final NumberSetting delay = number("Delay", 200, 50, 2000, 5, () -> fireballToggle.getValue() && fireballMode.getValue() == FireballMode.LAG);

    public enum Mode {
        NCP("NCP");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum FireballMode {
        LEGIT("Legit"),
        LAG("Lag");

        public final String name;

        FireballMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    private boolean canDisable;
    private int tick;

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        if (getSuffix() != (fireballToggle.getValue() ? fireballMode.getValue().toString() : mode.getValue().toString()))
            setSuffix(fireballToggle.getValue() ? fireballMode.getValue().toString() : mode.getValue().toString());

        if (!fireballToggle.getValue()) return;

        int slot = InventoryUtils.getItemSlot(Items.fire_charge);

        if (mc.thePlayer.onGroundTicks == 1) {
            MoveUtils.stop();
        }

        if (slot == -1) {
            setEnabled(false);
            return;
        }

        tick++;
        mc.thePlayer.inventory.currentItem = slot;

        RotationComponent.setRotations(new float[]{mc.thePlayer.rotationYaw, 90.0F}, 10.0D, RotationComponent.MoveFix.SILENT);

        if (fireballMode.getValue() == FireballMode.LAG) {
            LagComponent.enable(delay.getValue().intValue(), false);
        }

        if (tick == 2) {
            mc.rightClickMouse();
        }

        if (tick == 5 && fireballMode.getValue() == FireballMode.LEGIT) {
            setEnabled(false);
        }

        if (tick == 40 && fireballMode.getValue() == FireballMode.LAG) {
            setEnabled(false);
        }
    }

    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (mc.thePlayer == null) return;

        if (mc.thePlayer.onGround && !canDisable) {
            mc.thePlayer.jump();
        }

        if (mode.getValue() != Mode.NCP || fireballToggle.getValue()) return;

        if (mc.thePlayer.offGroundTicks > 21 && mc.thePlayer.offGroundTicks < 59) {
            mc.thePlayer.motionY = -0.2;
            canDisable = true;
        }

        if (mc.thePlayer.offGroundTicks == 1) {
            canDisable = true;
            event.setSpeed(1.5);
        }

        if (canDisable && mc.thePlayer.onGround) {
            setEnabled(false);
        }
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            canDisable = false;
        }
    }

    @Override
    public void onEnable() {
        canDisable = false;
        tick = 0;
    }

    @Override
    public void onDisable() {
        if (!fireballToggle.getValue() && mode.getValue() == Mode.NCP) {
            MoveUtils.stop();
        }

        if (fireballToggle.getValue() && fireballMode.getValue() == FireballMode.LAG) {
            LagComponent.disable();
        }
    }
}
