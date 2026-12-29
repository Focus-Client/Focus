package unlegit.focus.modules.impl.ghost;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.KillAuraModule;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

public class AutoClickerModule extends Module {

    public AutoClickerModule() {
        super("Auto Clicker", "Automatically clicks for you", ModuleCategory.GHOST);
    }

    public static final ModeSetting<KillAuraModule.CpsRandomization> cpsRandomization = mode("CPS Randomization", KillAuraModule.CpsRandomization.GAUSSIAN);
    public static final NumberSetting minCps = number("Min CPS", 9.0, 1, 20.0, 1.0);
    public static final NumberSetting maxCps = number("Max CPS", 13.0, 1, 20.0, 1.0);
    public static final BoolSetting weaponOnly = bool("Only Use Weapons", false);
    public static final BoolSetting breakBlocks = bool("Break Blocks", false);
    public static final NumberSetting breakDelay = number("Break Delay", 250.0, 0.0, 2000.0, 10.0, () -> breakBlocks.getValue());
    public static final BoolSetting rightClick = bool("Right Click", false);
    public static final NumberSetting rightMinCps = number("Right Min CPS", 9.0, 1, 20.0, 1.0, () -> rightClick.getValue());
    public static final NumberSetting rightMaxCps = number("Right Max CPS", 13.0, 1, 20.0, 1.0, () -> rightClick.getValue());
    public static final BoolSetting invClicker = bool("Auto Click in Inventory", false);
    public static final NumberSetting invDelay = number("Inventory Click Delay", 5.0, 0.0, 10.0, 1.0, () -> invClicker.getValue());

    private static final long TICK_MS = 50L;
    private static final int KEY_LEFT_SHIFT = 42;
    private static final int KEY_RIGHT_SHIFT = 54;

    private long nextAttackTime = 0;
    private long nextUseTime = 0;
    private long blockHoldStart = 0;
    private int heldClickTicks = 0;
    private int invClick = 0;
    private boolean attackKeyHeldByModule = false;
    private double chaosCps = 0.0;

    @EventLink
    public void onTick(TickEvent event) {
        if (getSuffix() != minCps.getValue().intValue() + "-" + maxCps.getValue().intValue()) {
            setSuffix(minCps.getValue().intValue() + "-" + maxCps.getValue().intValue());
        }

        updateHeldAttackKey();

        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null || mc.gameSettings == null) return;

        if (invClicker.getValue()) {
            tickInventoryClick();
        }

        if (mc.currentScreen != null) {
            releaseHeldAttackKey();
            blockHoldStart = 0;
            return;
        }

        long now = System.currentTimeMillis();

        tickRightClick(now);
        tickLeftClick(now);
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        resetState();
    }

    @Override
    public void onEnable() {
        resetState();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        resetState();
        super.onDisable();
    }

    private void resetState() {
        releaseHeldAttackKey();
        nextAttackTime = 0;
        nextUseTime = 0;
        blockHoldStart = 0;
        invClick = 0;
        chaosCps = 0.0;
    }

    private void tickLeftClick(long now) {
        if (!physicalKeyDown(mc.gameSettings.keyBindAttack)) {
            releaseHeldAttackKey();
            blockHoldStart = 0;
            return;
        }

        if (weaponOnly.getValue() && !isHoldingWeapon()) {
            releaseHeldAttackKey();
            blockHoldStart = 0;
            return;
        }

        if (!breakBlocks.getValue() && isLookingAtBlock()) {
            releaseHeldAttackKey();
            mc.gameSettings.keyBindAttack.setPressed(false);
            return;
        }

        if (shouldYieldToBreaking()) {
            releaseHeldAttackKey();
            return;
        }

        if (!attackTimerDone(now)) return;

        clickKeybindAttack();
    }

    private void tickRightClick(long now) {
        if (!rightClick.getValue()) {
            nextUseTime = 0;
            return;
        }

        KeyBinding useKey = mc.gameSettings.keyBindUseItem;

        if (!physicalKeyDown(useKey)) {
            nextUseTime = 0;
            return;
        }

        if (now < nextUseTime) return;

        long interval = computeDelay(rightMinCps.getValue().doubleValue(), rightMaxCps.getValue().doubleValue());
        nextUseTime = now - nextUseTime > TICK_MS ? now + interval : nextUseTime + interval;

        KeyBinding.onTick(useKey.getKeyCode());
    }

    private boolean isLookingAtBlock() {
        MovingObjectPosition hit = mc.objectMouseOver;
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
    }

    private boolean isHoldingWeapon() {
        ItemStack held = mc.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    private boolean shouldYieldToBreaking() {
        if (!breakBlocks.getValue() || !isLookingAtBlock()) {
            blockHoldStart = 0;
            return false;
        }

        long now = System.currentTimeMillis();
        if (blockHoldStart == 0) {
            blockHoldStart = now;
        }

        return now - blockHoldStart >= breakDelay.getValue().longValue();
    }

    private void tickInventoryClick() {
        GuiScreen gui = mc.currentScreen;
        boolean shiftDown = Keyboard.isKeyDown(KEY_LEFT_SHIFT) || Keyboard.isKeyDown(KEY_RIGHT_SHIFT);

        if (mc.thePlayer == null || gui == null || !Mouse.isButtonDown(0) || !shiftDown) {
            invClick = 0;
            return;
        }

        invClick++;
        clickScreen(gui);
    }

    private void clickScreen(GuiScreen gui) {
        if (invClick < invDelay.getValue().intValue()) return;
        int x = Mouse.getX() * gui.width / mc.displayWidth;
        int y = gui.height - Mouse.getY() * gui.height / mc.displayHeight - 1;

        try {
            gui.mouseClicked(x, y, 0);
            invClick = 0;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private boolean attackTimerDone(long now) {
        if (now < nextAttackTime) return false;

        long interval = computeDelay(minCps.getValue().doubleValue(), maxCps.getValue().doubleValue());
        nextAttackTime = now - nextAttackTime > TICK_MS ? now + interval : nextAttackTime + interval;
        return true;
    }

    private long computeDelay(double a, double b) {
        double min = Math.min(a, b);
        double max = Math.max(a, b);
        double range = max - min;
        ThreadLocalRandom random = ThreadLocalRandom.current();

        double cps = switch (cpsRandomization.getValue()) {
            case BASIC_RANDOM -> min + random.nextDouble() * range;
            case GAUSSIAN -> clamp((min + max) / 2.0 + random.nextGaussian() * Math.max(range / 4.0, 0.25), min, max);
            case ADVANCED_RANDOM -> {
                double base = min + random.nextDouble() * range;
                if (random.nextInt(8) == 0) {
                    base *= 0.6 + random.nextDouble() * 0.2;
                } else if (random.nextInt(10) == 0) {
                    base *= 1.1 + random.nextDouble() * 0.1;
                }
                yield clamp(base, 1.0, 40.0);
            }
            case CHAOS -> {
                if (chaosCps < min || chaosCps > max) {
                    chaosCps = (min + max) / 2.0;
                }
                chaosCps = clamp(chaosCps + random.nextGaussian() * Math.max(range * 0.5, 0.5), min, max);
                if (random.nextInt(12) == 0) {
                    chaosCps = min + random.nextDouble() * range;
                }
                yield chaosCps;
            }
        };

        return Math.max(1L, (long) (1000.0 / cps));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void clickKeybindAttack() {
        KeyBinding attackKey = mc.gameSettings.keyBindAttack;
        int keyCode = attackKey.getKeyCode();
        mc.setLeftClickCounter(0);
        attackKey.setPressed(false);
        KeyBinding.onTick(keyCode);
        attackKey.setPressed(true);
        attackKeyHeldByModule = true;
        heldClickTicks = 1;
    }

    private boolean physicalKeyDown(KeyBinding binding) {
        if (binding == null) return false;
        int keyCode = binding.getKeyCode();
        if (keyCode < 0) {
            int button = keyCode + 100;
            return button >= 0 && button < Mouse.getButtonCount() && Mouse.isButtonDown(button);
        }
        return keyCode > 0 && Keyboard.isKeyDown(keyCode);
    }

    private void restoreAttackKey() {
        if (!attackKeyHeldByModule) return;
        attackKeyHeldByModule = false;
        if (mc != null && mc.gameSettings != null && mc.gameSettings.keyBindAttack != null) {
            mc.gameSettings.keyBindAttack.setPressed(physicalKeyDown(mc.gameSettings.keyBindAttack));
        }
    }

    private void releaseHeldAttackKey() {
        restoreAttackKey();
        heldClickTicks = 0;
    }

    private void updateHeldAttackKey() {
        if (mc == null || mc.gameSettings == null || mc.gameSettings.keyBindAttack == null) return;
        if (heldClickTicks > 0) {
            heldClickTicks--;
            if (heldClickTicks == 0) {
                restoreAttackKey();
            }
        }
    }
}