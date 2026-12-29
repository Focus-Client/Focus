package unlegit.focus.modules.impl.player;

import net.minecraft.item.*;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.client.TimerUtils;

import java.util.List;
import java.util.function.Predicate;

public class AutoUseModule extends Module {
    public AutoUseModule() {
        super("Auto Use", "Automatically uses items when needed.", ModuleCategory.PLAYER);
    }

    public static final NumberSetting delay = number("Delay", 500, 0, 3000, 50, () -> anyEnabled());

    public static final SectionSetting potSection = section("Pot");
    public static final BoolSetting autoPot = potSection.bool("Auto Pot", true);
    public static final NumberSetting potHealth = potSection.number("Pot Health", 15, 1, 20, 1, () -> autoPot.getValue());
    public static final NumberSetting maxAimTicks = potSection.number("Max Aim Ticks", 10, 2, 30, 1, () -> autoPot.getValue());

    public static final SectionSetting gapSection = section("Gap");
    public static final BoolSetting autoGap = gapSection.bool("Auto Gap", true);
    public static final NumberSetting gapHealth = gapSection.number("Gap Health", 15, 1, 20, 1, () -> autoGap.getValue());

    public static final SectionSetting headSection = section("Head");
    public static final BoolSetting autoHead = headSection.bool("Auto Head", true);
    public static final NumberSetting headHealth = headSection.number("Head Health", 15, 1, 20, 1, () -> autoHead.getValue());

    public static final SectionSetting soupSection = section("Soup");
    public static final BoolSetting autoSoup = soupSection.bool("Auto Soup", false);
    public static final NumberSetting soupHealth = soupSection.number("Soup Health", 12, 1, 20, 1, () -> autoSoup.getValue());

    private final TimerUtils actionTimer = new TimerUtils();
    private long nextAction;

    private boolean aiming;
    private int aimSlot = -1;
    private int aimTicks;

    private boolean eating;
    private int eatTicks;
    private int returnSlot = -1;

    private static boolean anyEnabled() {
        return autoPot.getValue() || autoGap.getValue() || autoHead.getValue() || autoSoup.getValue();
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        if (Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) {
            setCancelled(true);
            if (aiming) stopAiming();
            if (eating) stopEating();
            return;
        }

        setCancelled(false);

        if (aiming) {
            handleAiming();
            return;
        }

        if (eating) {
            handleEating();
            return;
        }

        if (mc.currentScreen != null || !actionTimer.hasTimeElapsed(nextAction, false)) return;

        float health = mc.thePlayer.getHealth();

        if (autoHead.getValue() && health <= headHealth.getValue().floatValue() && mc.thePlayer.getAbsorptionAmount() <= 0) {
            int slot = findSlot(this::isHealingHead);
            if (slot != -1) {
                useInstantly(slot);
                return;
            }
        }

        if (autoSoup.getValue() && health <= soupHealth.getValue().floatValue()) {
            int slot = findSlot(stack -> stack.getItem() instanceof ItemSoup);
            if (slot != -1) {
                useInstantly(slot);
                return;
            }
        }

        if (!mc.thePlayer.onGround) return;

        if (autoGap.getValue() && health <= gapHealth.getValue().floatValue() && !mc.thePlayer.isPotionActive(Potion.regeneration)) {
            int slot = findSlot(stack -> stack.getItem() instanceof ItemAppleGold);
            if (slot != -1) {
                startEating(slot);
                return;
            }
        }

        if (autoPot.getValue()) {
            int slot = findSlot(this::isUsablePotion);
            if (slot != -1) {
                startAiming(slot);
            }
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        if (aiming) stopAiming();
        if (eating) stopEating();
    }

    private int findSlot(Predicate<ItemStack> predicate) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && predicate.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    private boolean isHealingHead(ItemStack stack) {
        return stack.getItem() instanceof ItemSkull && (stack.getMetadata() == 3 || ManagerModule.isHead(stack));
    }

    private boolean isUsablePotion(ItemStack stack) {
        if (!(stack.getItem() instanceof ItemPotion)) return false;

        List<PotionEffect> effects = ManagerModule.potionEffects(stack);
        if (effects == null || !ManagerModule.isGoodEffect(effects.getFirst())) return false;

        int id = effects.getFirst().getPotionID();
        Potion potion = Potion.potionTypes[id];

        boolean healing = id == Potion.regeneration.id || id == Potion.heal.id;
        if (healing && mc.thePlayer.getHealth() > potHealth.getValue().floatValue()) return false;

        PotionEffect active = mc.thePlayer.getActivePotionEffect(potion);
        return active == null || active.getDuration() == 0;
    }

    private void selectSlot(int slot) {
        if (mc.thePlayer.inventory.currentItem != slot) {
            mc.thePlayer.inventory.currentItem = slot;
            mc.playerController.syncCurrentPlayItem();
        }
    }

    private void useInstantly(int slot) {
        int previous = mc.thePlayer.inventory.currentItem;
        selectSlot(slot);
        PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(mc.thePlayer.getHeldItem()));
        selectSlot(previous);
        scheduleNext();
    }

    private void scheduleNext() {
        nextAction = delay.getValue().longValue();
        actionTimer.reset();
    }

    private void setCombatPaused(boolean paused) {
        if (KillAuraModule.target == null) return;
        if (!Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class).isEnabled()) return;
        KillAuraModule.canAttack = !paused;
    }

    private void startAiming(int slot) {
        setCombatPaused(true);
        KillAuraModule.rotationOverride = true;
        aiming = true;
        aimSlot = slot;
        aimTicks = 0;
    }

    private void handleAiming() {
        aimTicks++;

        ItemStack stack = mc.thePlayer.inventory.getStackInSlot(aimSlot);

        if (stack == null || !isUsablePotion(stack)) {
            stopAiming();
            return;
        }

        if (!ItemPotion.isSplash(stack.getMetadata())) {
            useInstantly(aimSlot);
            stopAiming();
            return;
        }

        float yaw = RotationComponent.rotations != null ? RotationComponent.rotations[0] : mc.thePlayer.rotationYaw;
        RotationComponent.setRotations(new float[]{yaw, 90.0f}, 10.0f, RotationComponent.MoveFix.SILENT);

        if (RotationComponent.rotations != null && RotationComponent.rotations[1] > 85.0f) {
            useInstantly(aimSlot);
            stopAiming();
            return;
        }

        if (aimTicks >= maxAimTicks.getValue().intValue()) {
            stopAiming();
        }
    }

    private void stopAiming() {
        KillAuraModule.rotationOverride = false;
        setCombatPaused(false);
        aiming = false;
        aimSlot = -1;
        aimTicks = 0;
        scheduleNext();
    }

    private void startEating(int slot) {
        returnSlot = mc.thePlayer.inventory.currentItem;
        selectSlot(slot);
        mc.gameSettings.keyBindUseItem.setPressed(true);
        setCombatPaused(true);
        eating = true;
        eatTicks = 0;
    }

    private void handleEating() {
        eatTicks++;

        ItemStack held = mc.thePlayer.getHeldItem();
        if (mc.thePlayer.isPotionActive(Potion.regeneration)
                || eatTicks > 40
                || held == null
                || !(held.getItem() instanceof ItemAppleGold)) {
            stopEating();
        }
    }

    private void stopEating() {
        mc.gameSettings.keyBindUseItem.setPressed(false);
        if (returnSlot != -1 && mc.thePlayer != null) {
            selectSlot(returnSlot);
        }
        setCombatPaused(false);
        eating = false;
        eatTicks = 0;
        returnSlot = -1;
        scheduleNext();
    }

    @Override
    public void onEnable() {
        aiming = false;
        eating = false;
        aimSlot = -1;
        returnSlot = -1;
        nextAction = 0;
        actionTimer.reset();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (aiming) stopAiming();
        if (eating) stopEating();
        super.onDisable();
    }
}