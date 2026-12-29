package unlegit.focus.modules.impl.player;

import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.network.play.client.C03PacketPlayer;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class FastEatModule extends Module {

    public FastEatModule() {
        super("Fast Eat", "Allows you to eat food faster", ModuleCategory.MOVEMENT);
    }

    public static ModeSetting<Mode> mode = new ModeSetting<>("Mode", Mode.PACKET);

    public static NumberSetting startTick = new NumberSetting("Start Tick", 14, 1, 31, 1, () -> mode.getValue() == Mode.PACKET);
    public static NumberSetting packets = new NumberSetting("Packets", 20, 1, 40, 1, () -> mode.getValue() == Mode.PACKET);

    public static NumberSetting timerSpeed = new NumberSetting("Timer Speed", 1.5, 1.0, 3.0, 0.05, () -> mode.getValue() == Mode.TIMER);

    public static NumberSetting bankSpeed = new NumberSetting("Bank Speed", 0.9, 0.5, 1.0, 0.05, () -> mode.getValue() == Mode.TIMER_BALANCE);
    public static NumberSetting spendSpeed = new NumberSetting("Spend Speed", 2.0, 1.0, 4.0, 0.05, () -> mode.getValue() == Mode.TIMER_BALANCE);
    public static NumberSetting maxBalance = new NumberSetting("Max Balance", 100, 10, 500, 5, () -> mode.getValue() == Mode.TIMER_BALANCE);

    private int balance;

    public enum Mode {
        PACKET("Packet"),
        TIMER("Timer"),
        TIMER_BALANCE("Timer Balance");

        private final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    @Override
    public void onEnable() {
        balance = 0;
    }

    @Override
    public void onDisable() {
        mc.timer.timerSpeed = 1.0F;
        balance = 0;
    }

    @EventLink
    public void onPreMotion(PreMotionEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        boolean consuming = isConsuming();

        switch (mode.getValue()) {
            case PACKET:
                mc.timer.timerSpeed = 1.0F;
                if (consuming && mc.thePlayer.getItemInUseDuration() >= startTick.getValue().intValue()) {
                    int count = packets.getValue().intValue();
                    for (int i = 0; i < count; i++) {
                        mc.getNetHandler().addToSendQueue(new C03PacketPlayer(mc.thePlayer.onGround));
                    }
                    mc.thePlayer.stopUsingItem();
                }
                break;

            case TIMER:
                mc.timer.timerSpeed = consuming ? timerSpeed.getValue().floatValue() : 1.0F;
                break;

            case TIMER_BALANCE:
                int cap = maxBalance.getValue().intValue();
                balance = Math.min(balance, cap);
                if (consuming && balance > 0) {
                    mc.timer.timerSpeed = spendSpeed.getValue().floatValue();
                    balance--;
                } else if (!consuming && balance < cap) {
                    mc.timer.timerSpeed = bankSpeed.getValue().floatValue();
                    balance++;
                } else {
                    mc.timer.timerSpeed = 1.0F;
                }
                break;
        }
    }

    private boolean isConsuming() {
        if (!mc.thePlayer.isUsingItem() || mc.thePlayer.getItemInUse() == null) {
            return false;
        }
        Item item = mc.thePlayer.getItemInUse().getItem();
        return item instanceof ItemFood || item instanceof ItemPotion;
    }
}