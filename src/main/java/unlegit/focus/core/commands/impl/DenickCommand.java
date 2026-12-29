package unlegit.focus.core.commands.impl;

import com.google.common.collect.Iterables;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.minecraft.client.network.NetworkPlayerInfo;
import unlegit.focus.Focus;
import unlegit.focus.core.commands.Command;
import unlegit.focus.utilities.impl.client.ClipboardUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static unlegit.focus.utilities.intefaces.IMinecraft.mc;

public class DenickCommand extends Command {

    public DenickCommand() {
        super("denick", "Shows the real name and UUID of a nicked player.", "denick");
    }

    @Override
    public void execute(String[] args) {
        if (args.length < 1) {
            Focus.Logger.chatLog("Usage: .denick <name>");
            return;
        }

        String name = args[0];

        if (mc.getNetHandler() == null) {
            return;
        }

        NetworkPlayerInfo playerInfo = mc.getNetHandler().getPlayerInfo(name);

        if (playerInfo == null) {
            Focus.Logger.chatLog("§cNo entity with name §o" + name + "§r");
            return;
        }

        GameProfile profile = playerInfo.getGameProfile();
        Property textures = Iterables.getFirst(profile.getProperties().get("textures"), null);

        if (textures == null) {
            Focus.Logger.chatLog("§cNo textures for entity with name §o" + name + "§r");
            return;
        }

        String decodedJson = new String(Base64.getDecoder().decode(textures.getValue().getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
        String realName = decodedJson.contains("profileName\" : \"") ? decodedJson.split("profileName\" : \"")[1].split("\"")[0] : "?";
        String realUuid = decodedJson.contains("profileId\" : \"") ? decodedJson.split("profileId\" : \"")[1].split("\"")[0] : "?";

        Focus.Logger.chatLog("§d" + profile.getName().replace("§", "&") + "§r -> " + realName + " (§o" + realUuid + "§r)");

        if (!realUuid.isEmpty() && !realUuid.equals("?")) {
            ClipboardUtils.copyText(realUuid);
        }
    }
}
