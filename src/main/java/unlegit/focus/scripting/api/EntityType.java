package unlegit.focus.scripting.api;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.angelscript.AngelScriptEngine;
import org.angelscript.ObjTypeFlags;
import org.angelscript.ScriptGeneric;
import unlegit.focus.utilities.impl.player.HealthTrackerUtils;
import unlegit.focus.utilities.intefaces.IMinecraft;

// Will he perform when he has money right in front of him?
public final class EntityType implements IMinecraft {

    private EntityType() {
    }

    public static long handle(Entity entity) {
        return entity == null ? 0L : entity.getEntityId() + 1L;
    }

    public static Entity resolve(long handle) {
        if (handle <= 0L || mc.theWorld == null) {
            return null;
        }

        return mc.theWorld.getEntityByID((int) handle - 1);
    }

    public static Entity arg(ScriptGeneric g, int index) {
        return resolve(g.getArgObject(index));
    }

    public static void register(AngelScriptEngine engine) {
        engine.registerObjectType("Entity", 0, ObjTypeFlags.REF | ObjTypeFlags.NOCOUNT);

        engine.registerObjectMethod("Entity", "bool valid() const", g -> bool(g, entity(g) != null));
        engine.registerObjectMethod("Entity", "bool self() const", g -> bool(g, entity(g) == mc.thePlayer));
        engine.registerObjectMethod("Entity", "bool player() const", g -> bool(g, entity(g) instanceof EntityPlayer));
        engine.registerObjectMethod("Entity", "bool living() const", g -> bool(g, entity(g) instanceof EntityLivingBase));
        engine.registerObjectMethod("Entity", "bool dead() const", g -> bool(g, entity(g) == null || entity(g).isDead));
        engine.registerObjectMethod("Entity", "int id() const", g -> {
            Entity entity = entity(g);
            g.setReturnDWord(entity == null ? -1 : entity.getEntityId());
        });
        engine.registerObjectMethod("Entity", "string name() const", g -> {
            Entity entity = entity(g);
            g.setReturnString(entity == null ? "" : entity.getName());
        });
        engine.registerObjectMethod("Entity", "string type() const", g -> {
            Entity entity = entity(g);
            g.setReturnString(entity == null ? "" : entity.getClass().getSimpleName());
        });
        engine.registerObjectMethod("Entity", "double x() const", g -> g.setReturnDouble(entityPos(g, 0)));
        engine.registerObjectMethod("Entity", "double y() const", g -> g.setReturnDouble(entityPos(g, 1)));
        engine.registerObjectMethod("Entity", "double z() const", g -> g.setReturnDouble(entityPos(g, 2)));
        engine.registerObjectMethod("Entity", "float yaw() const", g -> {
            Entity entity = entity(g);
            g.setReturnFloat(entity == null ? 0.0F : entity.rotationYaw);
        });
        engine.registerObjectMethod("Entity", "float pitch() const", g -> {
            Entity entity = entity(g);
            g.setReturnFloat(entity == null ? 0.0F : entity.rotationPitch);
        });
        engine.registerObjectMethod("Entity", "double motionX() const", g -> g.setReturnDouble(entityMotion(g, 0)));
        engine.registerObjectMethod("Entity", "double motionY() const", g -> g.setReturnDouble(entityMotion(g, 1)));
        engine.registerObjectMethod("Entity", "double motionZ() const", g -> g.setReturnDouble(entityMotion(g, 2)));
        engine.registerObjectMethod("Entity", "double width() const", g -> {
            Entity entity = entity(g);
            g.setReturnDouble(entity == null ? 0.0D : entity.width);
        });
        engine.registerObjectMethod("Entity", "double height() const", g -> {
            Entity entity = entity(g);
            g.setReturnDouble(entity == null ? 0.0D : entity.height);
        });
        engine.registerObjectMethod("Entity", "double eyeHeight() const", g -> {
            Entity entity = entity(g);
            g.setReturnDouble(entity == null ? 0.0D : entity.getEyeHeight());
        });
        engine.registerObjectMethod("Entity", "float health() const", g -> {
            Entity entity = entity(g);
            g.setReturnFloat(entity instanceof EntityLivingBase living ? HealthTrackerUtils.getHealth(living) : 0.0F);
        });
        engine.registerObjectMethod("Entity", "float maxHealth() const", g -> {
            Entity entity = entity(g);
            g.setReturnFloat(entity instanceof EntityLivingBase living ? HealthTrackerUtils.getMaxHealth(living) : 0.0F);
        });
        engine.registerObjectMethod("Entity", "int hurtTime() const", g -> {
            Entity entity = entity(g);
            g.setReturnDWord(entity instanceof EntityLivingBase living ? living.hurtTime : 0);
        });
        engine.registerObjectMethod("Entity", "bool invisible() const", g -> bool(g, entity(g) != null && entity(g).isInvisible()));
        engine.registerObjectMethod("Entity", "bool sneaking() const", g -> bool(g, entity(g) != null && entity(g).isSneaking()));
        engine.registerObjectMethod("Entity", "bool sprinting() const", g -> bool(g, entity(g) != null && entity(g).isSprinting()));
        engine.registerObjectMethod("Entity", "bool onGround() const", g -> bool(g, entity(g) != null && entity(g).onGround));
        engine.registerObjectMethod("Entity", "double distance() const", g -> {
            Entity entity = entity(g);
            g.setReturnDouble(mc.thePlayer == null || entity == null ? -1.0D : mc.thePlayer.getDistanceToEntity(entity));
        });
        engine.registerObjectMethod("Entity", "double distanceTo(Entity@) const", g -> {
            Entity entity = entity(g);
            Entity other = arg(g, 0);
            g.setReturnDouble(entity == null || other == null ? -1.0D : entity.getDistanceToEntity(other));
        });
    }

    private static Entity entity(ScriptGeneric g) {
        return resolve(g.getObject());
    }

    private static double entityPos(ScriptGeneric g, int axis) {
        Entity entity = entity(g);

        if (entity == null) {
            return 0.0D;
        }

        return axis == 0 ? entity.posX : axis == 1 ? entity.posY : entity.posZ;
    }

    private static double entityMotion(ScriptGeneric g, int axis) {
        Entity entity = entity(g);

        if (entity == null) {
            return 0.0D;
        }

        return axis == 0 ? entity.motionX : axis == 1 ? entity.motionY : entity.motionZ;
    }

    private static void bool(ScriptGeneric g, boolean value) {
        g.setReturnByte((byte) (value ? 1 : 0));
    }
}
