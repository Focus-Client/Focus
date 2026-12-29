package unlegit.focus.modules.impl.player;

import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.world.World;
import unlegit.focus.Focus;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.freecam.FreecamSpeedGui;

import java.util.List;

public class FreecamModule extends Module {

    private static final int SLOT_CONTROL = 0;
    private static final int SLOT_SPEED = 1;
    private static final int SLOT_WAND = 2;
    private static final int SLOT_BACK = 3;
    private static final int SLOTS = 4;

    private static final double EYE_HEIGHT = 1.62;
    private static final double MOUSE_FACTOR = 0.15;
    private static final double MAX_PICK = 128.0;

    public static final NumberSetting speed = number("Speed", 2, 1, 9, 1);

    private static final ItemStack[] tools = new ItemStack[SLOTS];

    private static CameraEntity camera;
    private static Vec3 pos = new Vec3(0.0, 0.0, 0.0);
    private static Vec3 prevPos = new Vec3(0.0, 0.0, 0.0);
    private static Vec3 motion = new Vec3(0.0, 0.0, 0.0);
    private static float yaw;
    private static float prevYaw;
    private static float pitch;
    private static float prevPitch;
    private static int tool;
    private static boolean active;
    private static boolean playerControl;
    private static Entity followTarget;

    public FreecamModule() {
        super("Freecam", "Detaches the camera and gives you a tool hotbar.", ModuleCategory.PLAYER);
    }

    @Override
    public void onEnable() {
        start();
    }

    @Override
    public void onDisable() {
        stop();
    }

    @EventLink
    public void onTick(TickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            stop();
            return;
        }

        if (camera == null || camera.worldObj != mc.theWorld) {
            start();
            if (camera == null) {
                return;
            }
        }

        if (mc.getRenderViewEntity() != camera) {
            mc.setRenderViewEntity(camera);
        }

        prevPos = pos;
        prevYaw = yaw;
        prevPitch = pitch;

        if (followTarget != null) {
            if (followTarget.isDead || followTarget.worldObj != mc.theWorld || !mc.theWorld.loadedEntityList.contains(followTarget)) {
                followTarget = null;
            } else {
                updateFollow();
                apply();
                return;
            }
        }

        if (playerControl) {
            motion = new Vec3(0.0, 0.0, 0.0);
            mc.thePlayer.rotationYaw = yaw;
            mc.thePlayer.rotationPitch = pitch;
            mc.thePlayer.rotationYawHead = yaw;
        } else if (mc.currentScreen == null && mc.inGameHasFocus) {
            move();
        }

        apply();
    }

    private void start() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        if (mc.thePlayer.isUsingItem() && mc.playerController != null) {
            mc.playerController.onStoppedUsingItem(mc.thePlayer);
        }

        camera = new CameraEntity(mc.theWorld);
        pos = new Vec3(mc.thePlayer.posX, mc.thePlayer.posY + mc.thePlayer.getEyeHeight(), mc.thePlayer.posZ);
        prevPos = pos;
        motion = new Vec3(0.0, 0.0, 0.0);
        yaw = mc.thePlayer.rotationYaw;
        prevYaw = yaw;
        pitch = mc.thePlayer.rotationPitch;
        prevPitch = pitch;
        tool = SLOT_CONTROL;
        playerControl = false;
        followTarget = null;
        active = true;
        buildTools();
        apply();
        mc.setRenderViewEntity(camera);
    }

    private void stop() {
        active = false;
        playerControl = false;
        followTarget = null;
        camera = null;
        motion = new Vec3(0.0, 0.0, 0.0);

        if (mc.thePlayer != null) {
            mc.setRenderViewEntity(mc.thePlayer);
        }
    }

    private static void apply() {
        if (camera == null) {
            return;
        }

        camera.setPosition(pos.xCoord, pos.yCoord, pos.zCoord);
        camera.lastTickPosX = prevPos.xCoord;
        camera.lastTickPosY = prevPos.yCoord;
        camera.lastTickPosZ = prevPos.zCoord;
        camera.prevPosX = prevPos.xCoord;
        camera.prevPosY = prevPos.yCoord;
        camera.prevPosZ = prevPos.zCoord;
        camera.rotationYaw = yaw;
        camera.rotationPitch = pitch;
        camera.prevRotationYaw = prevYaw;
        camera.prevRotationPitch = prevPitch;
    }

    private static void updateFollow() {
        prevPos = new Vec3(followTarget.lastTickPosX, followTarget.lastTickPosY + followTarget.getEyeHeight(), followTarget.lastTickPosZ);
        pos = new Vec3(followTarget.posX, followTarget.posY + followTarget.getEyeHeight(), followTarget.posZ);
        motion = new Vec3(0.0, 0.0, 0.0);
        prevYaw = yaw;
        prevPitch = pitch;
    }

    private static void move() {
        GameSettings settings = mc.gameSettings;
        boolean sprint = settings.keyBindSprint.isKeyDown();
        double flySpeed = flySpeed();
        double vertical = flySpeed * 3.0 * (sprint ? 2.0 : 1.0);

        if (settings.keyBindJump.isKeyDown()) {
            motion = motion.addVector(0.0, vertical, 0.0);
        }

        if (settings.keyBindSneak.isKeyDown()) {
            motion = motion.addVector(0.0, -vertical, 0.0);
        }

        float forward = (settings.keyBindForward.isKeyDown() ? 1.0F : 0.0F)
                - (settings.keyBindBack.isKeyDown() ? 1.0F : 0.0F);
        float strafe = (settings.keyBindLeft.isKeyDown() ? 1.0F : 0.0F)
                - (settings.keyBindRight.isKeyDown() ? 1.0F : 0.0F);

        motion = motion.add(relative(strafe, forward, flySpeed * (sprint ? 2.0 : 1.0)));
        pos = pos.add(motion);
        motion = new Vec3(motion.xCoord * 0.91, motion.yCoord * 0.6, motion.zCoord * 0.91);
    }

    private static Vec3 relative(float strafe, float forward, double acceleration) {
        double length = strafe * strafe + forward * forward;

        if (length < 1.0E-4) {
            return new Vec3(0.0, 0.0, 0.0);
        }

        double scale = acceleration / Math.max(1.0, Math.sqrt(length));
        double s = strafe * scale;
        double f = forward * scale;
        double radians = Math.toRadians(yaw);
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);
        return new Vec3(s * cos - f * sin, 0.0, f * cos + s * sin);
    }

    private static double flySpeed() {
        int level = speedLevel();
        double movementSpeed = level * 0.14 - (level >= 4 ? level * 0.05 : 0.0);
        return movementSpeed / 2.54;
    }

    public static int speedLevel() {
        return MathHelper.clamp_int((int) Math.round(speed.getValue()), 1, 9);
    }

    public static void setSpeed(int level) {
        speed.setValue((double) MathHelper.clamp_int(level, 1, 9));
        buildTools();
    }

    public static void turn(double deltaYaw, double deltaPitch) {
        if (!active) {
            return;
        }

        yaw = (float) (yaw + deltaYaw * MOUSE_FACTOR);
        pitch = MathHelper.clamp_float((float) (pitch + deltaPitch * MOUSE_FACTOR), -90.0F, 90.0F);

        if (camera != null) {
            camera.rotationYaw = yaw;
            camera.rotationPitch = pitch;
        }
    }

    public static boolean isActive() {
        return active && camera != null;
    }

    public static boolean blocksPlayerInput() {
        return isActive() && !playerControl;
    }

    public static boolean isControllingPlayer() {
        return isActive() && playerControl;
    }

    public static boolean isFollowing() {
        return followTarget != null;
    }

    public static int getSelectedSlot() {
        return active ? tool : SLOT_CONTROL;
    }

    public static boolean usesHeldItem() {
        return !active;
    }

    public static ItemStack getHotbarStack(int slot) {
        if (!active) {
            return null;
        }

        return slot >= 0 && slot < SLOTS ? tools[slot] : null;
    }

    public static void scroll(int direction) {
        if (!active) {
            return;
        }

        tool = Math.floorMod(tool - direction, SLOTS);
    }

    public static void selectSlot(int slot) {
        if (active && slot >= 0 && slot < SLOTS) {
            tool = slot;
        }
    }

    public static void click(boolean left) {
        if (!isActive() || left) {
            return;
        }

        if (followTarget != null) {
            followTarget = null;
            return;
        }

        if (mc.pointedEntity != null) {
            spectateEntity(mc.pointedEntity);
            return;
        }

        switch (tool) {
            case SLOT_CONTROL:
                playerControl = !playerControl;
                motion = new Vec3(0.0, 0.0, 0.0);
                buildTools();
                break;
            case SLOT_SPEED:
                mc.displayGuiScreen(new FreecamSpeedGui());
                break;
            case SLOT_WAND:
                teleport();
                break;
            case SLOT_BACK:
                FreecamModule module = Focus.INSTANCE.getModuleManager().getModule(FreecamModule.class);
                if (module != null && module.isEnabled()) {
                    module.setEnabled(false);
                }
                break;
            default:
                break;
        }
    }

    public static void updateMouseOver(float partialTicks) {
        if (!isActive() || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }

        Entity view = camera;
        mc.pointedEntity = null;

        Vec3 eyes = view.getPositionEyes(partialTicks);
        double reach = mc.playerController.getBlockReachDistance();
        double distance = Math.min(eyes.distanceTo(mc.thePlayer.getPositionEyes(partialTicks)) + reach + 1.0, MAX_PICK);
        Vec3 look = view.getLook(partialTicks);
        Vec3 end = eyes.addVector(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance);

        MovingObjectPosition blockHit = mc.theWorld.rayTraceBlocks(eyes, end);
        double bestDistance = blockHit == null ? distance * distance : blockHit.hitVec.squareDistanceTo(eyes);
        Entity bestEntity = null;
        Vec3 bestHit = null;

        AxisAlignedBB area = view.getEntityBoundingBox()
                .addCoord(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance)
                .expand(1.0, 1.0, 1.0);
        List<Entity> entities = mc.theWorld.getEntitiesInAABBexcluding(view, area,
                entity -> entity != mc.thePlayer && !isSpectator(entity) && entity.canBeCollidedWith());

        for (Entity entity : entities) {
            double border = entity.getCollisionBorderSize();
            MovingObjectPosition hit = entity.getEntityBoundingBox()
                    .expand(border, border, border)
                    .calculateIntercept(eyes, end);

            if (hit == null) {
                continue;
            }

            double hitDistance = eyes.distanceTo(hit.hitVec);

            if (hitDistance < bestDistance) {
                bestDistance = hitDistance;
                bestEntity = entity;
                bestHit = hit.hitVec;
            }
        }

        if (bestEntity != null) {
            mc.pointedEntity = bestEntity;
            mc.objectMouseOver = new MovingObjectPosition(bestEntity, bestHit);
        } else if (blockHit != null) {
            mc.objectMouseOver = blockHit;
        } else {
            mc.objectMouseOver = new MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS, end, null, new BlockPos(end));
        }

        Vec3 hit = mc.objectMouseOver.hitVec;

        if (hit != null && hit.distanceTo(mc.thePlayer.getPositionEyes(partialTicks)) > reach + 1.5) {
            mc.pointedEntity = null;
            mc.objectMouseOver = new MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS, hit, null, new BlockPos(hit));
        }
    }

    private static void spectateEntity(Entity target) {
        followTarget = target;
        prevYaw = yaw;
        prevPitch = pitch;
        yaw = target.rotationYaw;
        pitch = MathHelper.clamp_float(target.rotationPitch, -90.0F, 90.0F);
        updateFollow();
        apply();
    }

    private static void teleport() {
        Vec3 start = pos;
        Vec3 end = start.addVector(look().xCoord * 300.0, look().yCoord * 300.0, look().zCoord * 300.0);
        MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(start, end);

        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            BlockPos block = hit.getBlockPos();
            double top = mc.theWorld.getBlockState(block).getBlock().getBlockBoundsMaxY();
            moveTo(new Vec3(block.getX() + 0.5, block.getY() + top, block.getZ() + 0.5));
        }
    }

    private static boolean isSpectator(Entity entity) {
        return entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator();
    }

    private static void moveTo(Vec3 feet) {
        prevPos = pos;
        pos = feet.addVector(0.0, EYE_HEIGHT, 0.0);
        motion = new Vec3(0.0, 0.0, 0.0);
        apply();
    }

    private static Vec3 look() {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        return new Vec3(
                -Math.sin(yawRadians) * Math.cos(pitchRadians),
                -Math.sin(pitchRadians),
                Math.cos(yawRadians) * Math.cos(pitchRadians));
    }

    private static void buildTools() {
        tools[SLOT_CONTROL] = named(Items.lead, "\u00a7aPlayer Control \u00a77" + (playerControl ? "ON" : "OFF"));
        tools[SLOT_SPEED] = named(Items.sugar, "\u00a7bSpeed \u00a77" + speedLevel());
        tools[SLOT_WAND] = named(Items.blaze_rod, "\u00a75Magic Wand \u00a77Right click to teleport");
        tools[SLOT_BACK] = named(Items.feather, "\u00a77Back");
    }

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.setStackDisplayName(name);
        return stack;
    }

    private static final class CameraEntity extends Entity {
        private CameraEntity(World world) {
            super(world);
        }

        @Override
        protected void entityInit() {
        }

        @Override
        protected void readEntityFromNBT(NBTTagCompound tagCompound) {
        }

        @Override
        protected void writeEntityToNBT(NBTTagCompound tagCompound) {
        }

        @Override
        public float getEyeHeight() {
            return 0.0F;
        }

        @Override
        public boolean canBeCollidedWith() {
            return false;
        }
    }
}
