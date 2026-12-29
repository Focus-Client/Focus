package unlegit.focus.modules.impl.visual;

import net.minecraft.client.network.NetworkPlayerInfo;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.StringSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;

public class SkinChangerModule extends Module {

    public SkinChangerModule() {
        super("Skin Changer", "Changes your skin to another skin", ModuleCategory.VISUAL);
    }

    public static final BoolSetting slimSkin = bool("Slim", true);
    public static final BoolSetting customUrl = bool("Custom URL", false);
    public static final ModeSetting<Mode> skinMode = new ModeSetting<>("Skin", Mode.BOMBIES, () -> !customUrl.getValue());
    public static final StringSetting customSkinUrl = new StringSetting("URL", "https://s.namemc.com/i/270b21cfe8c63f6e.png", 256, customUrl::getValue);

    public enum Mode {
        IZUNA("izuna"),
        SKEPPY("Skeppy"),
        MARLOWWW("Marlowww"),
        BOMBIES("Bombies"),
        MARTIN_SUGAR_2K("MartinSugar2K"),
        PLA("PRC People's Liberation Army Soldier"),
        STALIN("Stalin"),
        PURRORCODE("purrorcode");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    private String lastAppliedState = "";

    public static SkinChangerModule instance() {
        return Focus.INSTANCE.getModuleManager().getModule(SkinChangerModule.class);
    }

    @Override
    public void onEnable() {
        lastAppliedState = "";
    }

    @Override
    public void onDisable() {
        if (mc.thePlayer == null || mc.getNetHandler() == null) {
            return;
        }

        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getGameProfile().getId());
        if (info != null) {
            info.resetPlayerTextures();
        }
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.getNetHandler() == null) {
            return;
        }

        String currentState = getURL() + "|" + slimSkin.getValue();
        if (currentState.equals(lastAppliedState)) {
            return;
        }

        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getGameProfile().getId());
        if (info != null) {
            info.resetPlayerTextures();
            lastAppliedState = currentState;
        }
    }

    public String getURL() {
        if (!customUrl.getValue()) {
            switch (skinMode.getValue()) {
                case IZUNA:
                    return "https://s.namemc.com/i/b95cabd61250a94d.png";
                case STALIN:
                    return "https://www.minecraftskins.com/uploads/skins/2021/10/28/famous-buff-imperialist-dictator-19223687.png?v980";
                case MARTIN_SUGAR_2K:
                    return "https://s.namemc.com/i/871094745e98ef86.png";
                case BOMBIES:
                    return "https://s.namemc.com/i/270b21cfe8c63f6e.png";
                case MARLOWWW:
                    return "https://s.namemc.com/i/241d5780cc237aee.png";
                case SKEPPY:
                    return "https://s.namemc.com/i/5f9997b3c42be686.png";
                case PLA:
                    return "https://www.minecraftskins.com/uploads/skins/2025/03/08/people-s-republic-of-china----people-s-liberation-army--pla----soldier---var-4-23106090.png?v980";
                case PURRORCODE:
                    return "https://s.namemc.com/i/8d783030de56191b.png";
                default:
                    return "";
            }
        } else {
            return customSkinUrl.getValue();
        }
    }
}
