package unlegit.focus.scripting.api;

import net.minecraft.entity.Entity;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.rendering.lwjgl.Mouse;
import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.player.PlayerUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class PlayerApi extends ApiSource {

    @Override
    public String namespace() {
        return "player";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("bool inWorld()", g -> bool(g, mc.thePlayer != null && mc.theWorld != null));
        fn.accept("string name()", g -> g.setReturnString(player().getName()));
        fn.accept("float health()", g -> g.setReturnFloat(player().getHealth()));
        fn.accept("double x()", g -> g.setReturnDouble(player().posX));
        fn.accept("double y()", g -> g.setReturnDouble(player().posY));
        fn.accept("double z()", g -> g.setReturnDouble(player().posZ));
        fn.accept("float yaw()", g -> g.setReturnFloat(player().rotationYaw));
        fn.accept("float pitch()", g -> g.setReturnFloat(player().rotationPitch));
        fn.accept("bool onGround()", g -> bool(g, player().onGround));
        fn.accept("double motionX()", g -> g.setReturnDouble(player().motionX));
        fn.accept("double motionY()", g -> g.setReturnDouble(player().motionY));
        fn.accept("double motionZ()", g -> g.setReturnDouble(player().motionZ));
        fn.accept("void setMotionX(double)", g -> player().motionX = g.getArgDouble(0));
        fn.accept("void setMotionY(double)", g -> player().motionY = g.getArgDouble(0));
        fn.accept("void setMotionZ(double)", g -> player().motionZ = g.getArgDouble(0));
        fn.accept("void setPosition(double, double, double)", g -> player().setPosition(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)));
        fn.accept("void setYaw(float)", g -> player().rotationYaw = g.getArgFloat(0));
        fn.accept("void setPitch(float)", g -> player().rotationPitch = g.getArgFloat(0));
        fn.accept("int hurtTime()", g -> g.setReturnDWord(player().hurtTime));
        fn.accept("float fallDistance()", g -> g.setReturnFloat(player().fallDistance));
        fn.accept("int ticksExisted()", g -> g.setReturnDWord(player().ticksExisted));
        fn.accept("bool isSprinting()", g -> bool(g, player().isSprinting()));
        fn.accept("void setSprinting(bool)", g -> player().setSprinting(boolArg(g, 0)));
        fn.accept("bool isSneaking()", g -> bool(g, player().isSneaking()));
        fn.accept("bool isUsingItem()", g -> bool(g, player().isUsingItem()));
        fn.accept("int heldSlot()", g -> g.setReturnDWord(player().inventory.currentItem));
        fn.accept("void setHeldSlot(int)", g -> player().inventory.currentItem = g.getArgDWord(0));
        fn.accept("bool inLiquid()", g -> bool(g, PlayerUtils.inLiquid()));
        fn.accept("bool onLiquid()", g -> bool(g, PlayerUtils.onLiquid()));
        fn.accept("bool isBlockUnder(double)", g -> bool(g, PlayerUtils.isBlockUnder(g.getArgDouble(0))));
        fn.accept("bool isDiagonal()", g -> bool(g, PlayerUtils.isDiagonal()));
        fn.accept("bool canSee(Entity@)", g -> {
            Entity entity = EntityType.arg(g, 0);
            bool(g, entity != null && PlayerUtils.canSeeEntity(entity));
        });
        fn.accept("bool inTeam(Entity@)", g -> {
            Entity entity = EntityType.arg(g, 0);
            bool(g, entity != null && PlayerUtils.inTeam(player(), entity));
        });
        fn.accept("Entity@ nearestTarget(double)", g ->
                g.setReturnObject(EntityType.handle(PlayerUtils.getNearestTarget(g.getArgDouble(0)))));
        fn.accept("bool isGoodPotion(int)", g -> bool(g, PlayerUtils.isGoodPotion(g.getArgDWord(0))));
        fn.accept("void holdAttack(bool)", g -> holdAttack(boolArg(g, 0)));
    }

    private static void holdAttack(boolean held) {
        int code = mc.gameSettings.keyBindAttack.getKeyCode();
        boolean physical = code < 0 ? Mouse.isButtonDown(code + 100) : code > 0 && Keyboard.isKeyDown(code);
        mc.gameSettings.keyBindAttack.setPressed(held || physical);
    }
}
