package unlegit.focus.modules.impl.ghost;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

import java.util.concurrent.ThreadLocalRandom;

public class TriggerBotModule extends Module {

    public TriggerBotModule() {
        super("Trigger Bot", "Automatically attacks when you look at an entity", ModuleCategory.GHOST);
    }

    public static final NumberSetting minCps = number("Min CPS", 8.0, 1.0, 25.0, 0.5);
    public static final NumberSetting maxCps = number("Max CPS", 14.0, 1.0, 25.0, 0.5);
    public static final BoolSetting weaponsOnly = bool("Weapons Only", false);

    private long lastClick = 0L;

    @EventLink
    public void onTick(TickEvent event) {
        if (getSuffix() != maxCps.getValue().intValue() + " CPS") {
            setSuffix(maxCps.getValue().intValue() + " CPS");
        }

        if (mc.currentScreen != null || !mc.inGameHasFocus) return;
        if (mc.thePlayer == null || mc.theWorld == null) return;

        if (mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY) return;

        if (weaponsOnly.getValue()) {
            if (mc.thePlayer.getHeldItem() == null
                    || !(mc.thePlayer.getHeldItem().getItem() instanceof ItemSword
                    || mc.thePlayer.getHeldItem().getItem() instanceof ItemTool)) {
                return;
            }
        }

        long now = System.currentTimeMillis();
        int cps = getHumanizedCPS();

        if (now - lastClick >= 1000L / cps) {
            KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode());
            lastClick = now;
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        lastClick = 0L;
    }

    @Override
    public void onEnable() {
        lastClick = 0L;
        super.onEnable();
    }

    private int getHumanizedCPS() {
        int min = minCps.getValue().intValue();
        int max = maxCps.getValue().intValue();

        if (min >= max) return max;

        double mean = (min + max) / 2.0;
        double deviation = (max - min) / 4.0;

        double val = ThreadLocalRandom.current().nextGaussian() * deviation + mean;
        val = Math.max(min, Math.min(max, val));
        val += ThreadLocalRandom.current().nextDouble(-0.4, 0.4);

        return (int) Math.round(val);
    }
}
