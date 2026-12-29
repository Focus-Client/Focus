package unlegit.focus.modules.impl.player;

import net.minecraft.block.Block;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.ItemBlock;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.player.movement.StrafeEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.render.FadeEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.font.FontUtils;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.movement.SpeedModule;
import unlegit.focus.modules.impl.visual.HudModule;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.math.MathUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.*;

public class ScaffoldModule extends Module {

    // woah I'm on the zah.

    public ScaffoldModule() {
        // w description?
        super("Scaffold", "Place blocks under you while walking.", ModuleCategory.PLAYER);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.NORMAL);
    public static final BoolSetting hypixelTelly = bool("Hypixel Safe", true, () -> mode.getValue() == Mode.TELLY);
    public static final NumberSetting tellyStraightTicks = number("Telly Straight Ticks", 6, 0, 8, 1, () -> mode.getValue() == Mode.TELLY && !hypixelTelly.getValue());
    public static final NumberSetting tellyDiagonalTicks = number("Telly Diagonal Ticks", 4, 0, 8, 1, () -> mode.getValue() == Mode.TELLY && !hypixelTelly.getValue());
    public static final NumberSetting tellyJumpDownTicks = number("Telly Jump Down Ticks", 1, 0, 8, 1, () -> mode.getValue() == Mode.TELLY && !hypixelTelly.getValue());

    public static final SectionSetting rotationsSection = section("Rotations");
    public static final ModeSetting<RotationMode> rotationMode = rotationsSection.mode("Rotation Mode", RotationMode.NORMAL);
    public static final NumberSetting reflectionSamples = rotationsSection.number("Reflection Samples", 12, 4, 32, 1, () -> rotationMode.getValue() == RotationMode.REFLECTION);
    public static final NumberSetting reflectionLookahead = rotationsSection.number("Reflection Lookahead", 1, 0, 5, 1, () -> rotationMode.getValue() == RotationMode.REFLECTION);
    public static final NumberSetting minRotationSpeed = rotationsSection.number("Min Rotation Speed", 3, 0, 10, 0.5f);
    public static final NumberSetting maxRotationSpeed = rotationsSection.number("Max Rotation Speed", 7, 0, 10, 0.5f);
    public static final ModeSetting<RayCastMode> rayCast = rotationsSection.mode("Ray Cast", RayCastMode.NORMAL);
    public static final BoolSetting moveFix = rotationsSection.bool("Move Fix", true);

    public static final SectionSetting placementSection = section("Placement");
    public static final NumberSetting minPlaceDelay = placementSection.number("Min Place Delay", 1, 0, 5, 1);
    public static final NumberSetting maxPlaceDelay = placementSection.number("Max Place Delay", 1, 0, 5, 1);
    public static final BoolSetting shouldSwing = placementSection.bool("Swing", false);

    public static final SectionSetting movementSection = section("Movement");
    public static final ModeSetting<SprintMode> sprintMode = movementSection.mode("Sprint Mode", SprintMode.NONE);
    public static final ModeSetting<AutoJumpMode> autoJump = movementSection.mode("Auto Jump", AutoJumpMode.NONE);

    public static final SectionSetting towerSection = section("Tower");
    public static final ModeSetting<TowerMode> towerMode = towerSection.mode("Tower Mode", TowerMode.NONE);
    public static final BoolSetting towerMove = towerSection.bool("Tower Move", true, () -> towerMode.getValue() != TowerMode.NONE);

    public static final BoolSetting autoDisable = bool("Auto Disable", false);

    private static final float TELLY_MAX_PLACE_YAW_ERROR = 40.0f;

    private ScaffoldUtils.BlockInfo blockInfo = null;
    private boolean shouldKeepY = false;
    private float rotSpeed = 10.0f;
    private int startY = 256;
    private float[] heldRotations = null;
    private int placeTicks = 0;
    private double currentPlaceDelay = 0;

    private boolean tellyNoPlace;
    private boolean tellyWasGrounded;
    private boolean tellyCycleActive;
    private boolean wasStackingJump;
    private boolean initialStackStepUsed;
    private int tellyRiseOffset;
    private float tellyYawJitter;

    private boolean strafeRight = true;
    private boolean strafing;
    private int breezilyStrafeTicks;
    private int breezilyTargetTicks = 3;

    public enum Mode {
        NORMAL("Normal"),
        TELLY("Telly"),
        BREEZILY("Breezily");
        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum RotationMode {
        NORMAL("Normal"),
        REFLECTION("Reflection");
        public final String name;

        RotationMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum SprintMode {
        NONE("None"),
        STOP_SPRINTING("Stop Sprinting"),
        VANILLA("Vanilla"),
        NCP("NCP");
        public final String name;

        SprintMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum TowerMode {
        NONE("None"),
        VANILLA("Vanilla"),
        POLAR("Polar"),
        HYPIXEL("Hypixel"),
        NCP("NCP");
        public final String name;

        TowerMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum RayCastMode {
        NONE("None"),
        NORMAL("Normal"),
        STRICT("Strict");
        public final String name;

        RayCastMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    public enum AutoJumpMode {
        NONE("None"),
        NORMAL("Normal"),
        KEEP_Y("Keep Y"),
        SMART_KEEP_Y("Smart Keep Y");
        public final String name;

        AutoJumpMode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    // this is so clean and organized, I love it. this is the best Scaffold in any of my clients ever.
    // some may say it's AI, but it's not :p
    @EventLink(value = EventPriority.HIGH)
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) return;

        // fuck .equals it was making fucking null pointers
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        updateTellyAndKeepY();
        blockInfo = ScaffoldUtils.getBlockInfo(shouldKeepY, startY);
        modes();
        rotations();
        sprint();
        tower();
        swap();
        place();
    }

    // holy if statement batman (update: no longer holy if statement batman, now holy bad looking code batman)
    @EventLink
    public void onStrafe(StrafeEvent event) {
        if (autoJump.getValue() != AutoJumpMode.NORMAL && autoJump.getValue() != AutoJumpMode.KEEP_Y) return;
        if (Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled()) return;
        if (mc.thePlayer.isPotionActive(Potion.jump)) return;
        if (!MoveUtils.canJump()) return;
        // on ViaVersion we would need to make this use key presses because ViaVersion motion is different
        mc.thePlayer.jump();
    }

    @EventLink
    public void onFade(FadeEvent event) {
        if (mc.thePlayer == null) return;

        // w string name?
        String properGrammar = ScaffoldUtils.blockCount() == 1 ? " block" : " blocks";

        ScaledResolution sr = new ScaledResolution(mc);
        int centerX = sr.getScaledWidth() / 2;
        int textWidth = FontUtils.getFont(HudModule.customFont.getValue() ? "focus" : "mc", 16).getStringWidth(String.valueOf(ScaffoldUtils.blockCount()) + EnumChatFormatting.WHITE + properGrammar);
        int textX = centerX - textWidth / 2 + 1;
        int textY = sr.getScaledHeight() / 2 + 12;
        FontUtils.getFont(HudModule.customFont.getValue() ? "focus" : "mc", 16).drawStringWithShadow(String.valueOf(ScaffoldUtils.blockCount()) + EnumChatFormatting.WHITE + properGrammar, textX, textY, ColorUtils.applyOpacity(ColorUtils.getColor().getRGB(), event.alpha));
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        if (autoDisable.getValue()) {
            NotificationComponent.pop(getLabel(), "World change detected, disabled Scaffold!");
            this.setEnabled(false);
        }
    }

    private boolean isHypixelKeepYStacking(boolean jumpHeld, boolean speedEnabled) {
        AutoJumpMode autoJumpMode = autoJump.getValue();
        return hypixelTelly.getValue() && mode.getValue() == Mode.TELLY && jumpHeld && MoveUtils.isMoving()
                && (autoJumpMode == AutoJumpMode.KEEP_Y || (autoJumpMode == AutoJumpMode.SMART_KEEP_Y && speedEnabled));
    }

    private void updateTellyAndKeepY() {
        boolean jumpHeld = mc.gameSettings.keyBindJump.isKeyDown();
        boolean moving = MoveUtils.isMoving();
        boolean grounded = mc.thePlayer.onGround;
        boolean speedEnabled = Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled();
        AutoJumpMode autoJumpMode = autoJump.getValue();
        boolean keepYStacking = isHypixelKeepYStacking(jumpHeld, speedEnabled);

        if (keepYStacking && !wasStackingJump) {
            startY = MathHelper.floor_double(mc.thePlayer.posY);
            tellyCycleActive = false;
            initialStackStepUsed = false;
        } else if (!keepYStacking && wasStackingJump) {
            if (grounded) {
                startY = MathHelper.floor_double(mc.thePlayer.posY);
            }
            tellyCycleActive = false;
            initialStackStepUsed = false;
        }
        wasStackingJump = keepYStacking;

        if (!moving) {
            tellyCycleActive = false;
        }

        boolean isTowering = !keepYStacking && towerMode.getValue() != TowerMode.NONE && jumpHeld && PlayerUtils.isBlockUnder(2);
        if (isTowering) {
            if (!towerMove.getValue() && moving) {
                isTowering = false;
            } else if (towerMove.getValue() && autoJumpMode == AutoJumpMode.SMART_KEEP_Y) {
                if (moving && !speedEnabled) {
                    isTowering = false;
                }
            }
        }

        if (isTowering) {
            startY = MathHelper.floor_double(mc.thePlayer.posY);
        } else if (!keepYStacking && (autoJumpMode == AutoJumpMode.KEEP_Y || autoJumpMode == AutoJumpMode.SMART_KEEP_Y)) {
            if (grounded || (autoJumpMode == AutoJumpMode.KEEP_Y && jumpHeld))
                startY = MathHelper.floor_double(mc.thePlayer.posY);
        }

        shouldKeepY = keepYStacking
                || (isTowering
                ? (autoJumpMode == AutoJumpMode.KEEP_Y || autoJumpMode == AutoJumpMode.SMART_KEEP_Y)
                : (moving && ((autoJumpMode == AutoJumpMode.KEEP_Y && !jumpHeld)
                || (autoJumpMode == AutoJumpMode.SMART_KEEP_Y && ((speedEnabled && !jumpHeld) || (!speedEnabled && jumpHeld))))));
    }

    private float getRotationSpeed(boolean diagonal, boolean faceForward) {
        if (faceForward) {
            return 10.0f;
        }
        // without (shouldKeepY || mc.gameSettings.keyBindJump.isKeyDown()) snap rotations would've been too slow.
        if (mode.getValue() == Mode.TELLY && hypixelTelly.getValue() && (shouldKeepY || mc.gameSettings.keyBindJump.isKeyDown())) {
            if (diagonal) {
                return 1.7f;
            }
            return RotationUtils.canSprintWithRotations() ? 2.0f : 1.4f;
        }
        return (float) MathUtils.getRandom(minRotationSpeed.getValue(), maxRotationSpeed.getValue());
    }

    private void rotations() {
        if (heldRotations == null) {
            heldRotations = new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
        }

        if (blockInfo != null) {
            if (rotationMode.getValue() == RotationMode.REFLECTION) {
                float[] candidate = RotationUtils.reflectionRotation(
                        blockInfo.blockPos(),
                        blockInfo.facing(),
                        RotationUtils.currentRotation(),
                        reflectionSamples.getValue().intValue(),
                        reflectionLookahead.getValue().intValue(),
                        mc.playerController.getBlockReachDistance()
                );

                if (candidate != null) {
                    heldRotations[0] = candidate[0];
                    heldRotations[1] = candidate[1];
                } else {
                    ScaffoldUtils.getRotationsToBlock(blockInfo.blockPos(), blockInfo.facing(), heldRotations);
                }
            } else {
                ScaffoldUtils.getRotationsToBlock(blockInfo.blockPos(), blockInfo.facing(), heldRotations);
            }

            if (mode.getValue() == Mode.BREEZILY && MoveUtils.isMoving()) {
                float snappedYaw = Math.round(RotationUtils.getMovementYaw() / 45.0f) * 45.0f;
                heldRotations[0] = MathHelper.wrapAngleTo180_float(snappedYaw - 180.0f);
                heldRotations[1] = Math.max(76.0f, Math.min(82.5f, heldRotations[1]));
            }
        }

        // lots of conditions here, but it's necessary to make sure the rotations are correct for all scenarios
        boolean speedEnabled = Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled();
        boolean jumpHeld = mc.gameSettings.keyBindJump.isKeyDown();
        boolean diagonal = PlayerUtils.isDiagonal();
        boolean keepYStacking = isHypixelKeepYStacking(jumpHeld, speedEnabled);
        boolean placeNeededOnGround = hypixelTelly.getValue() && jumpHeld && blockInfo != null;
        boolean faceForward = mode.getValue() == Mode.TELLY
                && !keepYStacking
                && ((jumpHeld || speedEnabled) || autoJump.getValue() == AutoJumpMode.NORMAL || autoJump.getValue() == AutoJumpMode.KEEP_Y)
                && mc.thePlayer.onGround
                && MoveUtils.isMoving()
                && (jumpHeld || !mc.thePlayer.isSprinting())
                && !placeNeededOnGround;

        if (heldRotations != null) {
            if (faceForward) {
                heldRotations[0] = RotationUtils.getMovementYaw() + tellyYawJitter;
                heldRotations[1] = 82.5f;
            }
            rotSpeed = getRotationSpeed(diagonal, faceForward);
            RotationComponent.setRotations(heldRotations, rotSpeed,
                    moveFix.getValue() ? RotationComponent.MoveFix.SILENT : RotationComponent.MoveFix.OFF);
        }
    }

    private void modes() {
        boolean speedEnabled = Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled();
        boolean jumpHeld = mc.gameSettings.keyBindJump.isKeyDown();
        boolean forwardHeld = Keyboard.isKeyDown(mc.gameSettings.keyBindForward.getKeyCode());
        boolean backHeld = Keyboard.isKeyDown(mc.gameSettings.keyBindBack.getKeyCode());
        boolean userMoving = forwardHeld || backHeld || (!strafing && MoveUtils.isMoving());
        boolean grounded = mc.thePlayer.onGround;
        AutoJumpMode autoJumpMode = autoJump.getValue();
        boolean hypixelSafe = hypixelTelly.getValue();
        boolean keepYStacking = isHypixelKeepYStacking(jumpHeld, speedEnabled);

        if (mode.getValue() == Mode.TELLY && ((jumpHeld || speedEnabled) || autoJumpMode == AutoJumpMode.NORMAL || autoJumpMode == AutoJumpMode.KEEP_Y)) {
            boolean diagonal = PlayerUtils.isDiagonal();

            // such a bitch that Hypixel ENFORCES a strict 2.2f max rotation speed when rotating towards block.
            // without this, the telly will fail to place blocks a lot more.
            if (hypixelSafe) {
                if (grounded && !tellyWasGrounded) {
                    tellyRiseOffset = Math.random() < 0.35 ? -1 : 0;
                    tellyYawJitter = (float) ((Math.random() - 0.5) * 3.0);
                    tellyCycleActive = MoveUtils.isMoving();
                } else if (!grounded && tellyWasGrounded && tellyCycleActive) {
                    tellyCycleActive = false;

                    if (keepYStacking) {
                        startY += 1;
                        initialStackStepUsed = true;
                    }
                }

                if (keepYStacking && !initialStackStepUsed && MoveUtils.isMoving()) {
                    startY += 1;
                    initialStackStepUsed = true;
                }
            } else {
                initialStackStepUsed = false;
                tellyRiseOffset = 0;
                tellyYawJitter = 0f;
            }
            tellyWasGrounded = grounded;

            int riseLimit = hypixelSafe
                    ? Math.max(2, (jumpHeld ? 2 : diagonal ? 4 : 5) + tellyRiseOffset)
                    : (jumpHeld ? tellyJumpDownTicks.getValue().intValue() : diagonal ? tellyDiagonalTicks.getValue().intValue() : tellyStraightTicks.getValue().intValue());
            boolean placeNeededOnGround = hypixelSafe && jumpHeld && blockInfo != null;
            boolean faceForward = !keepYStacking && grounded && MoveUtils.isMoving() && (jumpHeld || !mc.thePlayer.isSprinting()) && !placeNeededOnGround;
            boolean rising = !grounded && mc.thePlayer.motionY > 0.0 && mc.thePlayer.offGroundTicks <= riseLimit;

            tellyNoPlace = faceForward || rising;
        } else {
            tellyNoPlace = false;
            tellyWasGrounded = grounded;
            tellyCycleActive = false;
            initialStackStepUsed = false;
            tellyRiseOffset = 0;
            tellyYawJitter = 0f;
        }

        // this was improved on 12/17/2026 by yours truly :>
        if (mode.getValue() == Mode.BREEZILY) {
            if (userMoving) {
                breezilyStrafeTicks++;
                if (!strafing) {
                    strafing = true;
                    breezilyStrafeTicks = 0;
                    breezilyTargetTicks = grounded ? 3 : 2;
                } else if (breezilyStrafeTicks >= breezilyTargetTicks) {
                    strafeRight = !strafeRight;
                    breezilyStrafeTicks = 0;
                    breezilyTargetTicks = grounded ? (Math.random() < 0.25 ? 4 : 3) : 2;
                }

                mc.gameSettings.keyBindRight.setPressed(strafeRight);
                mc.gameSettings.keyBindLeft.setPressed(!strafeRight);
            } else if (strafing) {
                strafing = false;
                breezilyStrafeTicks = 0;
                mc.gameSettings.keyBindRight.setPressed(Keyboard.isKeyDown(mc.gameSettings.keyBindRight.getKeyCode()));
                mc.gameSettings.keyBindLeft.setPressed(Keyboard.isKeyDown(mc.gameSettings.keyBindLeft.getKeyCode()));
            }
        } else if (strafing) {
            strafing = false;
            breezilyStrafeTicks = 0;
            mc.gameSettings.keyBindRight.setPressed(Keyboard.isKeyDown(mc.gameSettings.keyBindRight.getKeyCode()));
            mc.gameSettings.keyBindLeft.setPressed(Keyboard.isKeyDown(mc.gameSettings.keyBindLeft.getKeyCode()));
        }
    }

    public void sprint() {
        switch (sprintMode.getValue()) {
            case STOP_SPRINTING:
                mc.gameSettings.keyBindSprint.setPressed(false);
                mc.thePlayer.setSprinting(false);
                break;
            case VANILLA:
                mc.thePlayer.setSprinting(MoveUtils.canOmniSprint());
                break;
            case NCP:
                // thanks river!
                mc.thePlayer.setSprinting(MoveUtils.canOmniSprint());
                if (!Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled() && !mc.gameSettings.keyBindJump.isKeyDown() && autoJump.getValue() != AutoJumpMode.NORMAL && autoJump.getValue() != AutoJumpMode.KEEP_Y) {
                    MoveUtils.strafe(MoveUtils.getBaseMoveSpeed() / 1.84f);
                }
                break;
        }
    }

    public void tower() {
        if (towerMode.getValue() == TowerMode.NONE || !mc.gameSettings.keyBindJump.isKeyDown() || !PlayerUtils.isBlockUnder(2) || mc.thePlayer.isPotionActive(Potion.jump))
            return;
        if (!towerMove.getValue() && MoveUtils.isMoving()) return;
        if (towerMove.getValue() && autoJump.getValue() == AutoJumpMode.SMART_KEEP_Y) {
            if (MoveUtils.isMoving() && !Focus.INSTANCE.getModuleManager().getModule(SpeedModule.class).isEnabled()) {
                return;
            }
        }

        switch (towerMode.getValue()) {
            case NCP:
                // thanks, Rise!
                if (mc.thePlayer.posY % 1.0D <= 0.00153598D) {
                    mc.thePlayer.setPosition(mc.thePlayer.posX, Math.floor(mc.thePlayer.posY), mc.thePlayer.posZ);
                    mc.thePlayer.motionY = 0.41998D;
                } else if (mc.thePlayer.posY % 1.0D < 0.1D && mc.thePlayer.onGround) {
                    mc.thePlayer.setPosition(mc.thePlayer.posX, Math.floor(mc.thePlayer.posY), mc.thePlayer.posZ);
                }
                break;
            case VANILLA:
                mc.thePlayer.motionY = 0.42;
                break;
            case HYPIXEL:
                // thanks, Rise! (part 2)
                Block block = mc.theWorld.getBlockState(new BlockPos(mc.thePlayer.getPositionVector().subtract(0, 1, 0))).getBlock();
                if (mc.thePlayer.isPotionActive(Potion.jump) || (block != null && !block.isFullBlock())) {
                    return;
                }

                if (mc.thePlayer.onGround && !MoveUtils.enoughMovementForSprinting()) {
                    mc.thePlayer.jump();
                }

                if (mc.thePlayer.offGroundTicks == 4 && !MoveUtils.isMoving() && MoveUtils.speed() == 0.0) {
                    mc.thePlayer.motionY -= 0.03;
                }

                if (mc.thePlayer.offGroundTicks == 5 && !MoveUtils.isMoving() && MoveUtils.speed() == 0.0) {
                    mc.thePlayer.motionY -= 0.5;
                }
                break;
            case POLAR:
                // dunno if this works? I got this method from larryngton
                // hint: it doesn't work, I think.
                double ground = mc.thePlayer.posY - MoveUtils.findGround(mc.thePlayer);

                if (!MoveUtils.isMovingMotion(mc.thePlayer) && mc.thePlayer.motionY < 0 && ground < 1.26) {
                    mc.thePlayer.motionY -= 0.091F;
                }
                break;
        }
    }

    private void swap() {
        // only swap when needed (most clients don't do this!)
        if (ScaffoldUtils.getBlockSlot() != -1 && mc.thePlayer.inventory.currentItem != ScaffoldUtils.getBlockSlot())
            SlotUtils.swap(ScaffoldUtils.getBlockSlot(), true);

        if (mc.thePlayer.getHeldItem() == null || !(mc.thePlayer.getHeldItem().getItem() instanceof ItemBlock)) {
            NotificationComponent.pop(getLabel(), "No blocks found, disabling Scaffold!");
            this.setEnabled(false);
        }
    }

    private void place() {
        placeTicks++;

        if (blockInfo == null || placeTicks < currentPlaceDelay) return;

        if (tellyNoPlace) return;

        if (mode.getValue() == Mode.TELLY && !(heldRotations == null || RotationComponent.rotations == null || Math.abs(MathHelper.wrapAngleTo180_float(RotationComponent.rotations[0] - heldRotations[0])) <= TELLY_MAX_PLACE_YAW_ERROR))
            return;

        if (rayCast.getValue() == RayCastMode.STRICT) {
            mc.silentRightClickMouse();
        } else {
            if (rayCast.getValue() == RayCastMode.NORMAL && RayCastUtils.overBlock(blockInfo.facing(), blockInfo.blockPos(), true) || rayCast.getValue() == RayCastMode.NONE) {
                mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, mc.thePlayer.getHeldItem(), blockInfo.blockPos(), blockInfo.facing(), ScaffoldUtils.computeHitVec(blockInfo.blockPos(), blockInfo.facing()));
                PacketUtils.sendPacket(new C0APacketAnimation());
            }
        }

        // this used swingItem() which caused double swings?
        // Luna you need to lock in I'm sorry vro.
        if (shouldSwing.getValue())
            mc.thePlayer.swingItemWithoutPacket();

        placeTicks = 0;
        currentPlaceDelay = MathUtils.getRandom(minPlaceDelay.getValue(), maxPlaceDelay.getValue());
    }

    @Override
    public void onEnable() {
        heldRotations = new float[]{mc.thePlayer.rotationYaw - 180.0f, 82.5f};
        blockInfo = null;
        placeTicks = 0;
        currentPlaceDelay = MathUtils.getRandom(minPlaceDelay.getValue(), maxPlaceDelay.getValue());
        breezilyStrafeTicks = 0;
        breezilyTargetTicks = 3;
        tellyNoPlace = false;
        tellyWasGrounded = mc.thePlayer != null && mc.thePlayer.onGround;
        wasStackingJump = false;
        tellyCycleActive = false;
        initialStackStepUsed = false;
        tellyRiseOffset = Math.random() < 0.35 ? -1 : 0;
        tellyYawJitter = (float) ((Math.random() - 0.5) * 3.0);
        shouldKeepY = autoJump.getValue() == AutoJumpMode.KEEP_Y || autoJump.getValue() == AutoJumpMode.SMART_KEEP_Y;
        startY = mc.thePlayer != null && shouldKeepY ? MathHelper.floor_double(mc.thePlayer.posY) : 256;
        FadeComponent.fadeIn(this);
    }

    @Override
    public void onDisable() {
        heldRotations = null;
        blockInfo = null;
        tellyNoPlace = false;
        tellyWasGrounded = false;
        wasStackingJump = false;
        tellyCycleActive = false;
        initialStackStepUsed = false;
        FadeComponent.fadeOut(this);
        if (mc.thePlayer != null) {
            if (strafing) {
                strafing = false;
                breezilyStrafeTicks = 0;
                mc.gameSettings.keyBindRight.setPressed(Keyboard.isKeyDown(mc.gameSettings.keyBindRight.getKeyCode()));
                mc.gameSettings.keyBindLeft.setPressed(Keyboard.isKeyDown(mc.gameSettings.keyBindLeft.getKeyCode()));
            }
            SlotUtils.swapBack();
        }
    }
}