package unlegit.focus.scripting.api;

import net.minecraft.entity.Entity;
import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.player.FriendUtils;
import unlegit.focus.utilities.impl.player.PlayerUtils;

import java.util.List;
import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class InternalApi extends ApiSource {

    @Override
    public String namespace() {
        return "internal";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("int entityCount()", g -> g.setReturnDWord(mc.theWorld == null ? 0 : mc.theWorld.loadedEntityList.size()));
        fn.accept("Entity@ entityAt(int)", g -> {
            List<Entity> entities = mc.theWorld == null ? List.of() : mc.theWorld.loadedEntityList;
            int index = g.getArgDWord(0);

            g.setReturnObject(EntityType.handle(index >= 0 && index < entities.size() ? entities.get(index) : null));
        });
        fn.accept("int playerCount()", g -> g.setReturnDWord(mc.theWorld == null ? 0 : mc.theWorld.playerEntities.size()));
        fn.accept("Entity@ playerAt(int)", g -> {
            List<Entity> players = mc.theWorld == null ? List.of() : List.copyOf(mc.theWorld.playerEntities);
            int index = g.getArgDWord(0);

            g.setReturnObject(EntityType.handle(index >= 0 && index < players.size() ? players.get(index) : null));
        });
        fn.accept("int targetCount(double)", g -> g.setReturnDWord(PlayerUtils.getNearestTargetList(g.getArgDouble(0)).size()));
        fn.accept("Entity@ targetAt(double, int)", g -> {
            List<Entity> targets = PlayerUtils.getNearestTargetList(g.getArgDouble(0));
            int index = g.getArgDWord(1);

            g.setReturnObject(EntityType.handle(index >= 0 && index < targets.size() ? targets.get(index) : null));
        });
        fn.accept("int friendCount()", g -> g.setReturnDWord(FriendUtils.getFriends().size()));
        fn.accept("string friendAt(int)", g -> {
            int index = g.getArgDWord(0);
            String name = "";

            for (String friend : FriendUtils.getFriends()) {
                if (index-- == 0) {
                    name = friend;
                    break;
                }
            }

            g.setReturnString(name);
        });
    }
}
