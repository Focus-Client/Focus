package unlegit.focus.modules.impl.visual;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.AntiBotModule;
import unlegit.focus.utilities.impl.player.FriendUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

public class InvisSeeModule extends Module {

    private static final float NONE = -1.0F;

    public InvisSeeModule() {
        super("Invis See", "Allows you to see invisible players.", ModuleCategory.VISUAL);
    }

    public static final NumberSetting opacity = number("Opacity", 50, 10, 100, 1);
    public static final BoolSetting ignoreTeammates = bool("Ignore Teammates", false);

    public float getAlpha(EntityLivingBase entity) {
        if (!isEnabled() || mc.thePlayer == null || !(entity instanceof EntityPlayer)) {
            return NONE;
        }

        EntityPlayer player = (EntityPlayer) entity;

        if (!player.isInvisible() || AntiBotModule.isBot(player)) {
            return NONE;
        }

        if (ignoreTeammates.getValue() && (PlayerUtils.inTeam(mc.thePlayer, player) || FriendUtils.isFriend(player.getName()))) {
            return NONE;
        }

        return opacity.getValue().floatValue() / 100.0F;
    }
}
