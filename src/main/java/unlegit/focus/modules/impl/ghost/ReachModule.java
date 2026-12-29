package unlegit.focus.modules.impl.ghost;

import net.minecraft.util.MovingObjectPosition;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.input.AttackEvent;
import unlegit.focus.core.events.impl.player.input.MouseOverEvent;
import unlegit.focus.core.events.impl.player.input.RightClickEvent;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;

public class ReachModule extends Module {

    public ReachModule() {
        super("Reach", "Gives you more attack reach", ModuleCategory.GHOST);
    }

    public static final NumberSetting minRange = number("Min Range", 3.0, 3.0, 6.0, 0.01);
    public static final NumberSetting maxRange = number("Max Range", 3.0, 3.0, 6.0, 0.01);

    @EventLink
    public void onMouseOver(MouseOverEvent event) {
        if (getSuffix() != String.format("%.2f", maxRange.getValue().floatValue())) {
            setSuffix(String.format("%.2f", maxRange.getValue().floatValue()));
        }

        event.setRange(MathUtils.getRandom(minRange.getValue(), maxRange.getValue()));
    }

    @EventLink
    public void onRightClick(RightClickEvent event) {
        if (mc.thePlayer == null || RotationComponent.rotations == null) return;

        MovingObjectPosition mop = RayCastUtils.rayCast(RotationComponent.rotations, 4.5);
        if (mop != null) {
            mc.objectMouseOver = mop;
        }
    }

    @EventLink
    public void onAttack(AttackEvent event) {
        if (event.target == null) {
            event.setCancelled(true);
        }
    }
}
