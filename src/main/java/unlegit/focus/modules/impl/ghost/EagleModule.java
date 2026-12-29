package unlegit.focus.modules.impl.ghost;

import net.minecraft.block.BlockAir;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockPos;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class EagleModule extends Module {

    public EagleModule() {
        super("Eagle", "Just like scaffold but legit and safe", ModuleCategory.GHOST);
    }

    public static final NumberSetting delay = number("Delay", 50.0, 0.0, 200.0, 10.0);
    public static final BoolSetting blockCheck = bool("Block Check", true);
    public static final BoolSetting dirCheck = bool("Direction Check", false);
    public static final BoolSetting sneakCheck = bool("Sneak Check", true);

    private boolean wasOver = false;
    private long lastSneakTime = 0;

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.gameSettings == null) return;

        if (getSuffix() != String.valueOf(delay.getValue().intValue())) {
            setSuffix(String.valueOf(delay.getValue().intValue()));
        }

        if (sneakCheck.getValue() && !Keyboard.isKeyDown(mc.gameSettings.keyBindSneak.getKeyCode())) {
            return;
        }

        if (!blockCheck.getValue() || (mc.thePlayer.getHeldItem() != null && mc.thePlayer.getHeldItem().getItem() instanceof ItemBlock) && !dirCheck.getValue() || mc.thePlayer.moveForward < 0) {
            if (mc.theWorld.getBlockState(new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY - 1, mc.thePlayer.posZ)).getBlock() instanceof BlockAir && mc.thePlayer.onGround) {
                mc.gameSettings.keyBindSneak.setPressed(true);
                wasOver = true;
            } else if (mc.thePlayer.onGround) {
                if (wasOver) {
                    lastSneakTime = System.currentTimeMillis();
                }

                long currentTime = System.currentTimeMillis();
                long delayTime = delay.getValue().longValue();
                long randomizedDelay = (long) (delayTime * (Math.random() * 0.1 + 0.95));

                if (currentTime - lastSneakTime >= randomizedDelay) {
                    mc.gameSettings.keyBindSneak.setPressed(!sneakCheck.getValue() && Keyboard.isKeyDown(mc.gameSettings.keyBindSneak.getKeyCode()));
                }

                wasOver = false;
            }
        } else {
            mc.gameSettings.keyBindSneak.setPressed(!sneakCheck.getValue() && Keyboard.isKeyDown(mc.gameSettings.keyBindSneak.getKeyCode()));
        }
    }
}
