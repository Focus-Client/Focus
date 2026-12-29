package unlegit.focus.scripting.api;

import net.minecraft.item.Item;
import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.player.InventoryUtils;
import unlegit.focus.utilities.impl.player.ScaffoldUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class InventoryApi extends ApiSource {

    @Override
    public String namespace() {
        return "inventory";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("int blockSlot()", g -> g.setReturnDWord(ScaffoldUtils.getBlockSlot()));
        fn.accept("int blockCount()", g -> g.setReturnDWord(ScaffoldUtils.blockCount()));
        fn.accept("int itemSlot(const string &in)", g -> {
            Item item = Item.getByNameOrId(g.getArgString(0));

            if (item == null) {
                throw new IllegalArgumentException("no item called '" + g.getArgString(0) + "'");
            }

            g.setReturnDWord(InventoryUtils.getItemSlot(item));
        });
        fn.accept("bool holdingSword()", g -> bool(g, InventoryUtils.isHoldingSword()));
        fn.accept("void swap(int, bool)", g -> SlotUtils.swap(g.getArgDWord(0), boolArg(g, 1)));
        fn.accept("void swap(int, bool, bool)", g -> SlotUtils.swap(g.getArgDWord(0), boolArg(g, 1), boolArg(g, 2)));
        fn.accept("void swapBack()", g -> SlotUtils.swapBack());
        fn.accept("bool swapped()", g -> bool(g, SlotUtils.isActive()));
    }
}
