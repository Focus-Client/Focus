package unlegit.focus.core.events.impl.player.movement;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.Minecraft;
import net.minecraft.potion.Potion;
import unlegit.focus.core.events.CancellableEvent;
import unlegit.focus.utilities.impl.player.MoveUtils;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;


@Getter
@Setter
@AllArgsConstructor
public final class StrafeEvent extends CancellableEvent {

    private float forward;
    private float strafe;
    private float friction;
    private float yaw;

    public void setSpeed(final double speed, final double motionMultiplier) {
        setFriction((float) (getForward() != 0 && getStrafe() != 0 ? speed * 0.98F : speed));
        Minecraft.getMinecraft().thePlayer.motionX *= motionMultiplier;
        Minecraft.getMinecraft().thePlayer.motionZ *= motionMultiplier;
    }

    public void setSpeed(final double speed) {
        setFriction((float) (getForward() != 0 && getStrafe() != 0 ? speed * 0.98F : speed));
        MoveUtils.stop();
    }

    public void setSpeed(float v, float v1, float v2) {
        float speedValue;
        if (mc.thePlayer.isPotionActive(Potion.moveSpeed)) {
            if (mc.thePlayer.getActivePotionEffect(Potion.moveSpeed).getAmplifier() == 0) {
                speedValue = v1;
            } else {
                speedValue = v2;
            }
        } else {
            speedValue = v;
        }
        setSpeed(speedValue);
    }
}
