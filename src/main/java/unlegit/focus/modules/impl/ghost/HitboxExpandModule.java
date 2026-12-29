package unlegit.focus.modules.impl.ghost;

import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.input.MouseOverEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.math.RayCastUtils;

public class HitboxExpandModule extends Module {

    public HitboxExpandModule() {
        super("Hitbox Expand", "Expands player hitboxes", ModuleCategory.GHOST);
    }

    public static final NumberSetting amount = number("Amount", 0.0, 0.0, 6.0, 0.1);

    @EventLink
    public void onMouseOver(MouseOverEvent event) {

        if (getSuffix() != String.format("%.1f", amount.getValue().floatValue())) {
            setSuffix(String.format("%.1f", amount.getValue().floatValue()));
        }

        event.setExpand(amount.getValue().floatValue());
    }

    @EventLink
    public void onRightClick(RightClickEvent event) {
        if (mc.thePlayer == null || RotationComponent.rotations == null) return;

        MovingObjectPosition mop = RayCastUtils.rayCast(RotationComponent.rotations, 4.5);
        if (mop != null) {
            mc.objectMouseOver = mop;
        }
    }
}
