package unlegit.focus.modules.impl.ghost;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C02PacketUseEntity;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class WTapModule extends Module {

    public WTapModule() {
        super("W Tap", "Resets sprint after hitting a target by briefly releasing forward.", ModuleCategory.GHOST);
    }

    public static final NumberSetting chance = number("Chance", 100, 0, 100, 1);
    public static final NumberSetting releaseDelay = number("Release Delay", 0, 0, 500, 50);
    public static final NumberSetting rePressDelay = number("Re-press Delay", 0, 0, 500, 50);

    private static final int VULNERABLE_RESISTANCE = 14;

    private boolean releasePending;
    private boolean rePressPending;
    private long releaseStart;
    private long rePressStart;

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;
        if (!(event.getPacket() instanceof C02PacketUseEntity packet)) return;
        if (packet.getAction() != C02PacketUseEntity.Action.ATTACK) return;

        Entity entity = packet.getEntityFromWorld(mc.theWorld);
        if (!(entity instanceof EntityLivingBase target)) return;
        if (releasePending || rePressPending) return;
        if (!isVulnerable(target)) return;
        if (Math.random() * 100.0 > chance.getValue().doubleValue()) return;

        releasePending = true;
        releaseStart = System.currentTimeMillis();
        handleRelease();
    }

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        if (mc.currentScreen != null) {
            if (releasePending || rePressPending) {
                restoreForwardKey();
            }
            return;
        }

        if (releasePending) {
            handleRelease();
        } else if (rePressPending) {
            handleRePress();
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        releasePending = false;
        rePressPending = false;
    }

    @Override
    public void onDisable() {
        if (mc.thePlayer != null && (releasePending || rePressPending)) {
            restoreForwardKey();
        }
        releasePending = false;
        rePressPending = false;
        super.onDisable();
    }

    private boolean isVulnerable(EntityLivingBase target) {
        return target.hurtResistantTime <= VULNERABLE_RESISTANCE;
    }

    private boolean isForwardPhysicallyDown() {
        KeyBinding forward = mc.gameSettings.keyBindForward;
        return Keyboard.isKeyDown(forward.getKeyCode());
    }

    private void handleRelease() {
        long elapsed = System.currentTimeMillis() - releaseStart;
        if (elapsed < releaseDelay.getValue().longValue()) return;

        mc.gameSettings.keyBindForward.setPressed(false);
        releasePending = false;
        rePressPending = true;
        rePressStart = System.currentTimeMillis();
    }

    private void handleRePress() {
        long elapsed = System.currentTimeMillis() - rePressStart;
        if (elapsed < rePressDelay.getValue().longValue()) return;

        if (isForwardPhysicallyDown()) {
            mc.gameSettings.keyBindForward.setPressed(true);
        }
        rePressPending = false;
    }

    private void restoreForwardKey() {
        mc.gameSettings.keyBindForward.setPressed(isForwardPhysicallyDown());
        releasePending = false;
        rePressPending = false;
    }
}