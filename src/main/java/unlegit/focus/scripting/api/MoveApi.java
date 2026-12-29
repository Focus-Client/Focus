package unlegit.focus.scripting.api;

import org.angelscript.ScriptCallback;
import unlegit.focus.utilities.impl.player.MoveUtils;

import java.util.function.BiConsumer;

// Will he perform when he has money right in front of him?
public class MoveApi extends ApiSource {

    @Override
    public String namespace() {
        return "move";
    }

    @Override
    public void register(BiConsumer<String, ScriptCallback> fn) {
        fn.accept("void stop()", g -> MoveUtils.stop());
        fn.accept("bool moving()", g -> bool(g, MoveUtils.isMoving()));
        fn.accept("bool onGround()", g -> bool(g, MoveUtils.isOnGround()));
        fn.accept("double speed()", g -> g.setReturnDouble(MoveUtils.speed()));
        fn.accept("void setSpeed(double)", g -> {
            player();
            MoveUtils.setSpeed(g.getArgDouble(0), mc.thePlayer.rotationYaw,
                    mc.thePlayer.movementInput.moveStrafe, mc.thePlayer.movementInput.moveForward);
        });
        fn.accept("void strafe()", g -> MoveUtils.strafe());
        fn.accept("void strafe(double)", g -> MoveUtils.strafe(g.getArgDouble(0)));
        fn.accept("double direction()", g -> g.setReturnDouble(MoveUtils.direction()));
        fn.accept("double baseSpeed()", g -> g.setReturnDouble(MoveUtils.getBaseMoveSpeed()));
        fn.accept("bool canJump()", g -> bool(g, MoveUtils.canJump()));
        fn.accept("bool isStraight()", g -> bool(g, MoveUtils.isStraight()));
        fn.accept("bool canOmniSprint()", g -> bool(g, MoveUtils.canOmniSprint()));
        fn.accept("bool enoughForSprint()", g -> bool(g, MoveUtils.enoughMovementForSprinting()));
        fn.accept("double predictedMotion(double, int)",
                g -> g.setReturnDouble(MoveUtils.predictedMotion(g.getArgDouble(0), g.getArgDWord(1))));
        fn.accept("double speedPotionAmp(double)", g -> g.setReturnDouble(MoveUtils.speedPotionAmp(g.getArgDouble(0))));
        fn.accept("double findGround()", g -> g.setReturnDouble(MoveUtils.findGround(player())));
        fn.accept("bool movingMotion()", g -> bool(g, MoveUtils.isMovingMotion(player())));
        fn.accept("double speedPosBased()", g -> g.setReturnDouble(MoveUtils.getSpeedPosBased(player())));
    }
}
