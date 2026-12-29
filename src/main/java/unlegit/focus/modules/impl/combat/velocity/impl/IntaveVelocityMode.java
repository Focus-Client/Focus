package unlegit.focus.modules.impl.combat.velocity.impl;

import net.minecraft.entity.EntityLivingBase;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.movement.HitSlowDownEvent;
import unlegit.focus.modules.impl.combat.VelocityModule;
import unlegit.focus.modules.impl.combat.velocity.VelocityMode;

public class IntaveVelocityMode extends VelocityMode {

    private boolean hitSlowdown = false;

    @EventLink
    public void onAttack(AttackEvent event) {
        switch (VelocityModule.instance().intaveMode.getValue()) {
            case INTAVE_OLD:
                if (event.target instanceof EntityLivingBase && mc.thePlayer.hurtTime > 0 && !isInLiquidOrWeb()) {
                    if (mc.thePlayer.onGround) {
                        mc.thePlayer.motionX *= 0.52;
                        mc.thePlayer.motionZ *= 0.52;
                    } else {
                        mc.thePlayer.motionX *= 0.8;
                        mc.thePlayer.motionZ *= 0.8;
                    }
                }
                break;
            case INTAVE_NEW:
                if (mc.thePlayer.hurtTime > 0) {
                    if (!hitSlowdown && mc.thePlayer.isSprinting()) {
                        mc.thePlayer.motionX *= 0.6D;
                        mc.thePlayer.motionZ *= 0.6D;
                        mc.thePlayer.setSprinting(false);
                    }
                    hitSlowdown = false;
                }
                break;
        }
    }

    @EventLink
    public void onHitSlowdown(HitSlowDownEvent event) {
        hitSlowdown = true;
    }

    private boolean isInLiquidOrWeb() {
        return mc.thePlayer.isInWater() || mc.thePlayer.isInLava() || mc.thePlayer.isInWeb;
    }
}
