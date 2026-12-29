package unlegit.focus.scripting.api;

import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import org.angelscript.ScriptCallback;
import org.angelscript.ScriptGeneric;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.utilities.impl.player.RotationUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class RotationApi extends ApiSource {

    private static float[] result = {0.0F, 0.0F};

    @Override
    public String namespace() {
        return "rotation";
    }

    private static Entity require(ScriptGeneric g, int index) {
        Entity entity = EntityType.arg(g, index);

        if (entity == null) {
            throw new IllegalArgumentException("null entity");
        }

        return entity;
    }

    private static RotationComponent.MoveFix fix(String name) {
        for (RotationComponent.MoveFix fix : RotationComponent.MoveFix.values()) {
            if (fix.name().equalsIgnoreCase(name)) {
                return fix;
            }
        }

        throw new IllegalArgumentException("move fix must be off, silent or strict");
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        // moveFix: "off", "silent" or "strict"
        fn.accept("void set(float, float, double, const string &in)",
                g -> RotationComponent.setRotations(new float[]{g.getArgFloat(0), g.getArgFloat(1)}, g.getArgDouble(2), fix(g.getArgString(3))));
        fn.accept("void set(float, float, double)",
                g -> RotationComponent.setRotations(new float[]{g.getArgFloat(0), g.getArgFloat(1)}, g.getArgDouble(2), RotationComponent.MoveFix.OFF));
        fn.accept("void setVisual(float, float)",
                g -> RotationComponent.setVisualRotations(new float[]{g.getArgFloat(0), g.getArgFloat(1)}));
        fn.accept("float movementYaw()", g -> g.setReturnFloat(RotationUtils.getMovementYaw()));
        fn.accept("bool canSprint()", g -> bool(g, RotationUtils.canSprintWithRotations()));
        fn.accept("float yawTo(Entity@)", g -> g.setReturnFloat(RotationUtils.getRotationsToEntity(require(g, 0))[0]));
        fn.accept("float pitchTo(Entity@)", g -> g.setReturnFloat(RotationUtils.getRotationsToEntity(require(g, 0))[1]));
        fn.accept("float yawTo(double, double, double)", g -> g.setReturnFloat(
                RotationUtils.getRotationsToVector(new Vec3(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)))[0]));
        fn.accept("float pitchTo(double, double, double)", g -> g.setReturnFloat(
                RotationUtils.getRotationsToVector(new Vec3(g.getArgDouble(0), g.getArgDouble(1), g.getArgDouble(2)))[1]));
        fn.accept("void smooth(float, float, double)", g -> result = RotationUtils.smooth(
                new float[]{g.getArgFloat(0), g.getArgFloat(1)}, g.getArgDouble(2)));
        fn.accept("void move(float, float, double)", g -> result = RotationUtils.move(
                new float[]{g.getArgFloat(0), g.getArgFloat(1)}, g.getArgDouble(2)));
        fn.accept("void fixSensitivity(float, float)", g -> result = RotationUtils.applySensitivityPatch(
                new float[]{g.getArgFloat(0), g.getArgFloat(1)}));
        fn.accept("void fixSensitivity(float, float, float, float)", g -> result = RotationUtils.applySensitivityPatch(
                new float[]{g.getArgFloat(0), g.getArgFloat(1)}, new float[]{g.getArgFloat(2), g.getArgFloat(3)}));
        fn.accept("float resultYaw()", g -> g.setReturnFloat(result[0]));
        fn.accept("float resultPitch()", g -> g.setReturnFloat(result[1]));
    }
}
