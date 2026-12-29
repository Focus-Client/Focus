package unlegit.focus.scripting.api;

import net.minecraft.client.entity.EntityPlayerSP;
import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import unlegit.focus.utilities.intefaces.IMinecraft;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public abstract class ApiSource implements IMinecraft {

    public abstract String namespace();

    public abstract void register(BiConsumer<String, ScriptCallback> fn);

    protected static void bool(ScriptGeneric g, boolean value) {
        g.setReturnByte((byte) (value ? 1 : 0));
    }

    protected static boolean boolArg(ScriptGeneric g, int index) {
        return g.getArgByte(index) != 0;
    }

    protected static EntityPlayerSP player() {
        if (mc.thePlayer == null) {
            throw new IllegalStateException("not in a world, check player::inWorld() first");
        }

        return mc.thePlayer;
    }
}
