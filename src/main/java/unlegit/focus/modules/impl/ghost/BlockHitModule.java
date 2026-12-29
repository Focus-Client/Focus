package unlegit.focus.modules.impl.ghost;

import net.minecraft.entity.EntityLivingBase;
import unlegit.focus.components.impl.BadPacketsComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.movement.PreMotionEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.TimerUtils;
import unlegit.focus.utilities.impl.player.InventoryUtils;

import java.util.concurrent.ThreadLocalRandom;

public class BlockHitModule extends Module {

    public BlockHitModule() {
        super("Block Hit", "Blocks your sword while hitting", ModuleCategory.GHOST);
    }

    public static final NumberSetting range = number("Range", 3, 1, 6, 0.05);
    public static final NumberSetting chance = number("Block Chance", 100, 0, 100, 1);
    public static final NumberSetting delay = number("Block Delay", 30, 1, 300, 1);
    public static final NumberSetting combo = number("Combo Delay", 30, 1, 300, 1);

    private final TimerUtils actionTimer = new TimerUtils();
    private final TimerUtils waitTimer = new TimerUtils();

    private boolean block;
    private boolean tryStartCombo;

    @EventLink
    public void onMotion(PreMotionEvent event) {
        if (getSuffix() != String.format("%s%%", chance.getValue().intValue())) {
            setSuffix(String.format("%s%%", chance.getValue().intValue()));
        }

        if (!mc.inGameHasFocus) return;

        if (tryStartCombo
                && waitTimer.hasTimeElapsed(ThreadLocalRandom.current().nextDouble(combo.getValue(), combo.getValue() + 0.01))
                && !BadPacketsComponent.bad()) {
            tryStartCombo = false;
            startCombo();
        }

        if (block
                && actionTimer.hasTimeElapsed(ThreadLocalRandom.current().nextDouble(delay.getValue(), delay.getValue() + 0.01))
                && !BadPacketsComponent.bad()) {
            finishCombo();
        }
    }

    @EventLink(EventPriority.HIGH)
    public void onAttack(AttackEvent event) {
        if (block) return;

        EntityLivingBase target = event.target;

        if (mc.thePlayer == null || target == null
                || !(Math.random() <= chance.getValue() / 100)
                || !InventoryUtils.isHoldingSword()
                || mc.thePlayer.getDistanceToEntity(target) > range.getValue()) {
            return;
        }

        tryStartCombo();
    }

    @Override
    public void onDisable() {
        finishCombo();
        tryStartCombo = false;
        super.onDisable();
    }

    private void finishCombo() {
        block = false;
        mc.gameSettings.keyBindUseItem.setPressed(false);
    }

    private void startCombo() {
        if (mc.thePlayer == null) return;
        if (!Keyboard.isKeyDown(mc.gameSettings.keyBindForward.getKeyCode())) return;

        block = true;
        mc.gameSettings.keyBindUseItem.setPressed(true);
        actionTimer.reset();
    }

    private void tryStartCombo() {
        tryStartCombo = true;
        waitTimer.reset();
    }
}
