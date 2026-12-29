package unlegit.focus.modules.impl.combat;

import net.minecraft.block.BlockLiquid;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.ScaffoldModule;

public class AutoExtinguishModule extends Module {

    public static final BoolSetting killAuraNotTargeting = bool("Kill Aura Not Targeting", true);

    private int prevSlot = -1;
    private int targetSlot = -1;
    private int stage = 0;
    private int delayTicks = 0;
    private boolean overriding;

    public AutoExtinguishModule() {
        super("Auto Extinguish", "Automatically extinguishes you when you're on fire", ModuleCategory.COMBAT);
    }

    @Override
    public void onDisable() {
        this.resetState();
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        this.resetState();
    }

    private void resetState() {
        if (prevSlot != -1) {
            if (mc.thePlayer != null) {
                mc.thePlayer.inventory.currentItem = prevSlot;
                mc.playerController.updateController();
            }
            prevSlot = -1;
        }
        targetSlot = -1;
        stage = 0;
        delayTicks = 0;
        this.restoreAura();
    }

    private void claimAura() {
        KillAuraModule.rotationOverride = true;
        KillAuraModule.canAttack = false;
        KillAuraModule.externalControl = true;
        overriding = true;
    }

    private void restoreAura() {
        if (!overriding) return;
        KillAuraModule.rotationOverride = false;
        KillAuraModule.canAttack = true;
        KillAuraModule.externalControl = false;
        overriding = false;
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        ScaffoldModule scaffold = Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);
        KillAuraModule aura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        boolean auraTargeting = killAuraNotTargeting.getValue() && aura != null && aura.isEnabled() && KillAuraModule.target != null;

        if (!mc.thePlayer.isBurning() || mc.thePlayer.isUsingItem() || (scaffold != null && scaffold.isEnabled()) || auraTargeting) {
            this.resetState();
            return;
        }

        if (delayTicks > 0) {
            RotationComponent.setRotations(new float[]{mc.thePlayer.rotationYaw, 90f}, 10, RotationComponent.MoveFix.SILENT);
            delayTicks--;
            return;
        }

        switch (stage) {
            case 0:
                BlockPos feetPos = new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
                if (mc.theWorld.getBlockState(feetPos).getBlock() instanceof BlockLiquid) return;

                for (int i = 0; i < 9; i++) {
                    ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
                    if (stack != null && stack.getItem() == Items.water_bucket) {
                        targetSlot = i;
                        break;
                    }
                }
                if (targetSlot == -1) return;

                prevSlot = mc.thePlayer.inventory.currentItem;
                mc.thePlayer.inventory.currentItem = targetSlot;
                mc.playerController.updateController();
                this.claimAura();
                RotationComponent.setRotations(new float[]{mc.thePlayer.rotationYaw, 90f}, 10, RotationComponent.MoveFix.SILENT);
                stage = 1;
                delayTicks = 5;
                break;

            case 1:
                RotationComponent.setRotations(new float[]{mc.thePlayer.rotationYaw, 90f}, 10, RotationComponent.MoveFix.SILENT);
                mc.rightClickMouse();
                stage = 2;
                delayTicks = 2;
                break;

            case 2:
                if (prevSlot != -1) {
                    mc.thePlayer.inventory.currentItem = prevSlot;
                    mc.playerController.updateController();
                }
                this.resetState();
                break;
        }
    }
}
