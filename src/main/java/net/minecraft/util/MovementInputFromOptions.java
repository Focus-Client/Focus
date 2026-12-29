package net.minecraft.util;

import net.minecraft.client.settings.GameSettings;
import unlegit.focus.Focus;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.modules.impl.player.FreecamModule;

public class MovementInputFromOptions extends MovementInput
{
    private final GameSettings gameSettings;

    public MovementInputFromOptions(GameSettings gameSettingsIn)
    {
        this.gameSettings = gameSettingsIn;
    }

    public void updatePlayerMoveState()
    {
        if (FreecamModule.blocksPlayerInput())
        {
            this.moveStrafe = 0.0F;
            this.moveForward = 0.0F;
            this.jump = false;
            this.sneak = false;
            return;
        }

        this.moveStrafe = 0.0F;
        this.moveForward = 0.0F;

        if (this.gameSettings.keyBindForward.isKeyDown())
        {
            ++this.moveForward;
        }

        if (this.gameSettings.keyBindBack.isKeyDown())
        {
            --this.moveForward;
        }

        if (this.gameSettings.keyBindLeft.isKeyDown())
        {
            ++this.moveStrafe;
        }

        if (this.gameSettings.keyBindRight.isKeyDown())
        {
            --this.moveStrafe;
        }

        this.jump = this.gameSettings.keyBindJump.isKeyDown();
        this.sneak = this.gameSettings.keyBindSneak.isKeyDown();

        MoveEvent moveInputEvent = new MoveEvent(this.moveForward, this.moveStrafe, this.jump, this.sneak, 0.3D);
        Focus.INSTANCE.getEventBus().post(moveInputEvent);

        final double sneakMultiplier = moveInputEvent.getSneakSlowDownMultiplier();
        this.moveForward = moveInputEvent.getForward();
        this.moveStrafe = moveInputEvent.getStrafe();
        this.jump = moveInputEvent.isJump();
        this.sneak = moveInputEvent.isSneak();

        if (this.sneak)
        {
            this.moveStrafe = (float)((double)this.moveStrafe * sneakMultiplier);
            this.moveForward = (float)((double)this.moveForward * sneakMultiplier);
        }
    }
}
