package unlegit.focus.modules.impl.player;

import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.intefaces.IMinecraft;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public class AntiBotModule extends Module implements IMinecraft {

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_]{1,16}$");
    private static final Set<UUID> BOTS = new HashSet<>();

    public static final BoolSetting tablist = bool("Tablist", true);
    public static final BoolSetting validName = bool("Valid Name", true);
    public static final BoolSetting age = bool("Age", true);
    public static final BoolSetting latency = bool("Latency", true);

    public AntiBotModule() {
        super("Anti Bot", "Filters bots out of targets and displays.", ModuleCategory.PLAYER);
    }

    public static boolean isBot(Entity entity) {
        return entity instanceof EntityPlayer player && isBot(player);
    }

    public static boolean isBot(EntityPlayer player) {
        if (player == null || mc.thePlayer == null || player == mc.thePlayer) {
            return false;
        }

        return BOTS.contains(UUID.nameUUIDFromBytes(player.getName().getBytes(StandardCharsets.UTF_8)));
    }

    @EventLink
    public void onTick(TickEvent event) {
        BOTS.clear();

        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }

        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player == mc.thePlayer) {
                continue;
            }

            if (check(player)) {
                BOTS.add(UUID.nameUUIDFromBytes(player.getName().getBytes(StandardCharsets.UTF_8)));
            }
        }
    }

    private static boolean check(EntityPlayer player) {
        if (age.getValue() && player.ticksExisted < 20) {
            return true;
        }

        NetworkPlayerInfo entry = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(player.getUniqueID());

        if (tablist.getValue() && entry == null) {
            return true;
        }

        if (entry == null) {
            return false;
        }

        if (latency.getValue() && entry.getResponseTime() == 0) {
            return true;
        }

        if (validName.getValue()) {
            String name = entry.getGameProfile().getName();

            if (name == null || !VALID_NAME.matcher(name).matches() || name.contains("NPC")) {
                return true;
            }
        }

        return false;
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        BOTS.clear();
    }

    @Override
    public void onDisable() {
        BOTS.clear();
    }
}
