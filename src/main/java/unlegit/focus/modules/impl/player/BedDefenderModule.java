package unlegit.focus.modules.impl.player;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.movement.MoveEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.BedDefenseSetting;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.combat.KillAuraModule;
import unlegit.focus.modules.impl.player.beddefense.BedAnchor;
import unlegit.focus.modules.impl.player.beddefense.BedDefenseBlockType;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePlacement;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePreset;
import unlegit.focus.modules.impl.player.beddefense.BedDefenseRecorder;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.BlockUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

import java.util.ArrayList;
import java.util.List;

public class BedDefenderModule extends Module {

    private static final float ROTATION_SPEED = 10.0F;
    private static final float AIM_TOLERANCE = 4.0F;

    public static final BedDefenseSetting defenses = new BedDefenseSetting();
    public static final BoolSetting optimizeMovement = bool("Optimize Movement", false);
    public static final NumberSetting waitToPlace = number("Wait To Place", 0, 0, 3, 1);

    public static final BedDefenseRecorder recorder = new BedDefenseRecorder(defenses);

    private static final class Target {
        final BlockPos pos;
        final BedDefenseBlockType type;
        final int blockId;

        Target(BlockPos pos, BedDefenseBlockType type, int blockId) {
            this.pos = pos;
            this.type = type;
            this.blockId = blockId;
        }
    }

    private static final class Plan {
        final BedDefensePreset preset;
        final List<Target> targets;
        final boolean complete;

        Plan(BedDefensePreset preset, List<Target> targets, boolean complete) {
            this.preset = preset;
            this.targets = targets;
            this.complete = complete;
        }
    }

    private static final class Aim {
        final float yaw;
        final float pitch;

        Aim(float yaw, float pitch) {
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    private static final class Placement {
        final BlockPos against;
        final EnumFacing face;
        final Aim aim;

        Placement(BlockPos against, EnumFacing face, Aim aim) {
            this.against = against;
            this.face = face;
            this.aim = aim;
        }
    }

    private record MoveInput(float forward, float strafe, double directionX, double directionZ) {
    }

    private final List<Target> pending = new ArrayList<>();
    private boolean building;
    private Vec3 bedSearchOrigin;
    private String presetName;
    private long nextSearchAt;
    private int waitTicks;
    private boolean swapped;
    private int currentSlot = -1;
    private BlockPos movementTarget;
    private int movementTicks;
    private boolean jumping;
    private double jumpDirectionX;
    private double jumpDirectionZ;

    public BedDefenderModule() {
        super("Bed Defender", "Automatically builds the selected defense around your bed.", ModuleCategory.PLAYER);
    }

    @Override
    public void onEnable() {
        pending.clear();
        building = false;
        waitTicks = 0;
        swapped = false;
        currentSlot = -1;
        presetName = null;
        nextSearchAt = 0L;
        movementTarget = null;
        movementTicks = 0;
        jumping = false;
        jumpDirectionX = 0;
        jumpDirectionZ = 0;
        bedSearchOrigin = mc.thePlayer != null ? mc.thePlayer.getPositionVector() : null;
    }

    @Override
    public void onDisable() {
        pending.clear();
        building = false;
        waitTicks = 0;
        movementTarget = null;
        movementTicks = 0;
        jumping = false;
        jumpDirectionX = 0;
        jumpDirectionZ = 0;
        if (swapped || SlotUtils.isActive()) {
            SlotUtils.swapBack();
        }
        swapped = false;
        currentSlot = -1;
        RotationComponent.setActive(false);
    }

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) {
            return;
        }
        if (mc.currentScreen != null) {
            return;
        }
        if (!building) {
            findPlan();
            return;
        }
        if (isInterrupted()) {
            stopBuilding();
            return;
        }
        if (waitTicks >= 1) {
            waitTicks--;
        }
        while (!pending.isEmpty() && matches(pending.get(0))) {
            pending.remove(0);
        }
        if (pending.isEmpty()) {
            NotificationComponent.pop(getLabel(), "Finished building " + presetName + " at your bed.");
            finish();
            return;
        }
        Target target = pending.get(0);
        if (!BlockUtils.isReplaceable(target.pos)) {
            finish();
            return;
        }
        int slot = selectMaterialSlot(target);
        if (slot < 0) {
            NotificationComponent.pop(getLabel(), "You do not have enough materials in your hotbar.");
            finish();
            return;
        }
        if (slot != currentSlot) {
            SlotUtils.swap(slot, false);
            swapped = true;
            currentSlot = slot;
        }
        ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
        if (stack == null) {
            return;
        }
        Placement placement = findPlacement(target.pos, stack);
        if (placement == null) {
            return;
        }
        float[] targetRotations = new float[]{placement.aim.yaw, placement.aim.pitch};
        RotationComponent.setRotations(targetRotations, ROTATION_SPEED, RotationComponent.MoveFix.SILENT);
        float[] current = RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
        if (Math.abs(MathHelper.wrapAngleTo180_float(current[0] - targetRotations[0])) > AIM_TOLERANCE
                || Math.abs(current[1] - targetRotations[1]) > AIM_TOLERANCE) {
            return;
        }
        if (waitTicks >= 1) {
            return;
        }
        MovingObjectPosition hit = RayCastUtils.rayCastBlock(current, mc.playerController.getBlockReachDistance(),
                placement.against, placement.face);
        if (hit == null || hit.hitVec == null) {
            return;
        }
        if (!mc.theWorld.checkNoEntityCollision(new AxisAlignedBB(target.pos, target.pos.add(1, 1, 1)), null)) {
            return;
        }
        if (mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, stack,
                placement.against, placement.face, hit.hitVec)) {
            PacketUtils.sendPacket(new C0APacketAnimation());
            waitTicks = waitToPlace.getValue().intValue();
        }
    }

    private boolean isInterrupted() {
        if (mc.playerController.getIsHittingBlock()) {
            return true;
        }
        KillAuraModule killAura = Focus.INSTANCE.getModuleManager().getModule(KillAuraModule.class);
        return killAura != null && killAura.isEnabled() && KillAuraModule.target != null;
    }

    private void findPlan() {
        long now = System.currentTimeMillis();
        if (now < nextSearchAt) {
            return;
        }
        Vec3 origin = bedSearchOrigin != null ? bedSearchOrigin : mc.thePlayer.getPositionVector();
        BedAnchor anchor = BedAnchor.findNearbyBed(origin);
        if (anchor == null) {
            nextSearchAt = now + 100L;
            return;
        }
        Plan plan = selectPlan(anchor);
        if (plan == null) {
            NotificationComponent.pop(getLabel(), "You do not have enough materials in your hotbar.");
            setEnabled(false);
            return;
        }
        if (plan.targets.isEmpty()) {
            if (plan.complete) {
                NotificationComponent.pop(getLabel(), plan.preset.getName() + " is already complete at your bed.");
            } else {
                NotificationComponent.pop(getLabel(), "The remaining defense positions are obstructed.");
            }
            setEnabled(false);
            return;
        }
        presetName = plan.preset.getName();
        pending.clear();
        pending.addAll(plan.targets);
        building = true;
        waitTicks = 0;
        swapped = false;
        currentSlot = -1;
    }

    private Plan selectPlan(BedAnchor anchor) {
        Plan obstructed = null;
        for (BedDefensePreset preset : defenses.getValue()) {
            if (!preset.enabled) {
                continue;
            }
            int[] remaining = new int[9];
            for (int slot = 0; slot < 9; slot++) {
                ItemStack stack = mc.thePlayer.inventory.mainInventory[slot];
                remaining[slot] = stack == null ? 0 : (mc.playerController.isInCreativeMode() ? 256 : stack.stackSize);
            }
            List<Target> targets = new ArrayList<>();
            boolean complete = true;
            boolean enough = true;
            for (BedDefensePlacement placement : preset.placements) {
                BlockPos pos = new BlockPos(
                        anchor.origin.getX() + placement.z * anchor.forwardX + placement.x * anchor.lateralX,
                        anchor.origin.getY() + placement.y,
                        anchor.origin.getZ() + placement.z * anchor.forwardZ + placement.x * anchor.lateralZ);
                Block block = mc.theWorld.getBlockState(pos).getBlock();
                boolean matches = placement.type == BedDefenseBlockType.OTHER
                        ? Block.getIdFromBlock(block) == placement.blockId
                        : placement.type.blocks.contains(block);
                if (matches) {
                    continue;
                }
                if (!block.isReplaceable(mc.theWorld, pos)) {
                    complete = false;
                    continue;
                }
                int chosen = -1;
                for (int slot = 0; slot < 9; slot++) {
                    if (remaining[slot] < 1) {
                        continue;
                    }
                    ItemStack stack = mc.thePlayer.inventory.mainInventory[slot];
                    if (stack == null || !(stack.getItem() instanceof ItemBlock itemBlock)) {
                        continue;
                    }
                    Block held = itemBlock.getBlock();
                    if (placement.type == BedDefenseBlockType.OTHER
                            ? Block.getIdFromBlock(held) == placement.blockId
                            : placement.type.blocks.contains(held)) {
                        chosen = slot;
                        break;
                    }
                }
                if (chosen == -1) {
                    enough = false;
                    break;
                }
                remaining[chosen]--;
                targets.add(new Target(pos, placement.type, placement.blockId));
                complete = false;
            }
            if (!enough) {
                continue;
            }
            Plan plan = new Plan(preset, targets, complete);
            if (complete || !targets.isEmpty()) {
                return plan;
            }
            if (obstructed == null) {
                obstructed = plan;
            }
        }
        return obstructed;
    }

    private boolean matches(Target target) {
        Block block = mc.theWorld.getBlockState(target.pos).getBlock();
        if (target.type == BedDefenseBlockType.OTHER) {
            return Block.getIdFromBlock(block) == target.blockId;
        }
        return target.type.blocks.contains(block);
    }

    private int selectMaterialSlot(Target target) {
        int selected = mc.thePlayer.inventory.currentItem;
        if (matchesSlot(target, mc.thePlayer.inventory.mainInventory[selected])) {
            return selected;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (matchesSlot(target, mc.thePlayer.inventory.mainInventory[slot])) {
                return slot;
            }
        }
        return -1;
    }

    private boolean matchesSlot(Target target, ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemBlock itemBlock)) {
            return false;
        }
        Block block = itemBlock.getBlock();
        if (target.type == BedDefenseBlockType.OTHER) {
            return Block.getIdFromBlock(block) == target.blockId;
        }
        return target.type.blocks.contains(block);
    }

    private Placement findPlacement(BlockPos targetPos, ItemStack stack) {
        if (!(stack.getItem() instanceof ItemBlock itemBlock)) {
            return null;
        }
        float[] current = RotationUtils.currentRotation();
        Placement best = null;
        double bestDelta = Double.MAX_VALUE;
        for (EnumFacing face : EnumFacing.VALUES) {
            BlockPos against = targetPos.offset(face.getOpposite());
            if (BlockUtils.isReplaceable(against)) {
                continue;
            }
            Block block = BlockUtils.blockAt(against);
            if (block.getMaterial() == Material.air || BlockUtils.isInteractable(block)) {
                continue;
            }
            if (!itemBlock.canPlaceBlockOnSide(mc.theWorld, against, face, mc.thePlayer, stack)) {
                continue;
            }
            Aim aim = findAim(against, face, current);
            if (aim == null) {
                continue;
            }
            double delta = Math.abs(MathHelper.wrapAngleTo180_float(aim.yaw - current[0]))
                    + Math.abs(aim.pitch - current[1]);
            if (delta < bestDelta) {
                bestDelta = delta;
                best = new Placement(against, face, aim);
            }
        }
        return best;
    }

    private Aim findAim(BlockPos against, EnumFacing face, float[] current) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0F);
        double reach = mc.playerController.getBlockReachDistance();
        Aim best = null;
        double bestDelta = Double.MAX_VALUE;
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 5; j++) {
                Vec3 point = facePoint(against, face, 0.1 + 0.2 * i, 0.1 + 0.2 * j);
                double dx = point.xCoord - eyes.xCoord;
                double dy = point.yCoord - eyes.yCoord;
                double dz = point.zCoord - eyes.zCoord;
                double flat = Math.sqrt(dx * dx + dz * dz);
                float yaw = MathHelper.wrapAngleTo180_float((float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F);
                float pitch = MathHelper.clamp_float((float) (-(Math.atan2(dy, flat) * 180.0D / Math.PI)), -90.0F, 90.0F);
                if (RayCastUtils.rayCastBlock(new float[]{yaw, pitch}, reach, against, face) == null) {
                    continue;
                }
                double delta = Math.abs(MathHelper.wrapAngleTo180_float(yaw - current[0])) + Math.abs(pitch - current[1]);
                if (delta < bestDelta) {
                    bestDelta = delta;
                    best = new Aim(yaw, pitch);
                }
            }
        }
        return best;
    }

    private Vec3 facePoint(BlockPos pos, EnumFacing side, double u, double v) {
        double x = pos.getX();
        double y = pos.getY();
        double z = pos.getZ();
        switch (side) {
            case UP:
                return new Vec3(x + u, y + 1.0D, z + v);
            case DOWN:
                return new Vec3(x + u, y, z + v);
            case NORTH:
                return new Vec3(x + u, y + v, z);
            case SOUTH:
                return new Vec3(x + u, y + v, z + 1.0D);
            case WEST:
                return new Vec3(x, y + u, z + v);
            default:
                return new Vec3(x + 1.0D, y + u, z + v);
        }
    }

    private void stopBuilding() {
        pending.clear();
        building = false;
        waitTicks = 0;
        movementTarget = null;
        movementTicks = 0;
        jumping = false;
        jumpDirectionX = 0;
        jumpDirectionZ = 0;
        if (swapped || SlotUtils.isActive()) {
            SlotUtils.swapBack();
        }
        swapped = false;
        currentSlot = -1;
        RotationComponent.setActive(false);
        setEnabled(false);
    }

    private void finish() {
        stopBuilding();
    }

    @EventLink
    public void onMove(MoveEvent event) {
        if (!optimizeMovement.getValue() || isMovementKeyDown()) {
            jumping = false;
            jumpDirectionX = 0;
            jumpDirectionZ = 0;
            return;
        }
        if (!building || pending.isEmpty()) {
            movementTarget = null;
            movementTicks = 0;
            jumping = false;
            jumpDirectionX = 0;
            jumpDirectionZ = 0;
            return;
        }
        BlockPos pos = pending.get(0).pos;
        if (!pos.equals(movementTarget)) {
            movementTarget = pos;
            movementTicks = 0;
            jumping = false;
            jumpDirectionX = 0;
            jumpDirectionZ = 0;
        }
        float[] current = RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
        if (Math.abs(MathHelper.wrapAngleTo180_float(current[0] - faceYaw(pos))) < 25.0F) {
            movementTicks = 0;
            jumping = false;
            jumpDirectionX = 0;
            jumpDirectionZ = 0;
            return;
        }
        if (jumping) {
            if (!mc.thePlayer.onGround) {
                MoveInput input = movementInput(jumpDirectionX, jumpDirectionZ);
                applyMovement(event, input, true);
                return;
            }
            jumping = false;
            jumpDirectionX = 0;
            jumpDirectionZ = 0;
        }
        if (++movementTicks < 2) {
            return;
        }
        AxisAlignedBB box = new AxisAlignedBB(pos, pos.add(1, 1, 1));
        Vec3 playerPos = mc.thePlayer.getPositionVector();
        Vec3 center = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        double x = center.xCoord - playerPos.xCoord;
        double z = center.zCoord - playerPos.zCoord;
        double horizontal = Math.hypot(x, z);
        if (mc.thePlayer.getEntityBoundingBox().intersectsWith(box)) {
            if (horizontal >= 0.01D) {
                steer(event, -x, -z);
            } else {
                double yaw = mc.thePlayer.rotationYaw * 0.0174532925199433D;
                steer(event, Math.sin(yaw), -Math.cos(yaw));
            }
            return;
        }
        Vec3 nearest = closestPoint(playerPos, box);
        double distanceSq = playerPos.squareDistanceTo(nearest);
        double reach = mc.playerController.isInCreativeMode() ? 5.0D : 4.5D;
        double nearReach = Math.max(0.0D, reach - 0.3D);
        double height = center.yCoord - mc.thePlayer.getPositionEyes(1.0F).yCoord;
        if (height > 0.75D && distanceSq < reach * reach && mc.thePlayer.onGround && canJumpInPlace()) {
            if (horizontal < 0.75D) {
                event.setJump(true);
                return;
            }
            if (startJump(event, x, z)) {
                return;
            }
        }
        if (mc.thePlayer.onGround && jumpToward(event, x, z)) {
            return;
        }
        if (distanceSq >= nearReach * nearReach || horizontal > 2.25D) {
            steer(event, x, z);
            return;
        }
        if (height > 0.75D && mc.thePlayer.onGround && canJumpInPlace()) {
            event.setJump(true);
        }
    }

    private static float faceYaw(BlockPos pos) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0F);
        double dx = pos.getX() + 0.5D - eyes.xCoord;
        double dz = pos.getZ() + 0.5D - eyes.zCoord;
        return MathHelper.wrapAngleTo180_float((float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F);
    }

    private static Vec3 closestPoint(Vec3 point, AxisAlignedBB box) {
        return new Vec3(
                MathHelper.clamp_double(point.xCoord, box.minX, box.maxX),
                MathHelper.clamp_double(point.yCoord, box.minY, box.maxY),
                MathHelper.clamp_double(point.zCoord, box.minZ, box.maxZ));
    }

    private void applyMovement(MoveEvent event, MoveInput input, boolean jump) {
        event.setForward(input.forward());
        event.setStrafe(input.strafe());
        if (jump) {
            event.setJump(true);
        }
    }

    private boolean canWalk(double x, double z) {
        AxisAlignedBB next = mc.thePlayer.getEntityBoundingBox().offset(x * 0.35D, 0, z * 0.35D);
        List<AxisAlignedBB> collisions = mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, next);
        if (!collisions.isEmpty()) {
            next = next.offset(0, mc.thePlayer.stepHeight, 0);
            if (!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, next).isEmpty()) {
                return false;
            }
        }
        return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, next.offset(0, -0.25D, 0)).isEmpty();
    }

    private boolean canJump(double x, double z) {
        AxisAlignedBB original = mc.thePlayer.getEntityBoundingBox();
        AxisAlignedBB next = original.offset(x * 0.35D, 0, z * 0.35D);
        List<AxisAlignedBB> collisions = mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, next);
        if (collisions.isEmpty()) {
            return false;
        }
        double highest = Double.NEGATIVE_INFINITY;
        for (AxisAlignedBB collision : collisions) {
            highest = Math.max(highest, collision.maxY);
        }
        double height = highest - original.minY;
        if (mc.thePlayer.stepHeight >= height || height > 1.05D) {
            return false;
        }
        double rise = height + 0.01D;
        if (!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, original.offset(0, rise, 0)).isEmpty()) {
            return false;
        }
        AxisAlignedBB raised = next.offset(0, rise, 0);
        if (!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, raised).isEmpty()) {
            return false;
        }
        return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, raised.offset(0, -0.09D, 0)).isEmpty();
    }

    private boolean canJumpInPlace() {
        AxisAlignedBB raised = mc.thePlayer.getEntityBoundingBox().offset(0, 0.42D, 0);
        return mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, raised).isEmpty();
    }

    private void steer(MoveEvent event, double x, double z) {
        if (!mc.thePlayer.onGround) {
            return;
        }
        double length = Math.hypot(x, z);
        if (length < 0.001D) {
            return;
        }
        x /= length;
        z /= length;
        MoveInput input = movementInput(x, z);
        if (!canWalk(input.directionX(), input.directionZ())) {
            if (canJump(input.directionX(), input.directionZ())) {
                applyMovement(event, input, true);
                jumping = true;
                jumpDirectionX = input.directionX();
                jumpDirectionZ = input.directionZ();
                return;
            }
            input = movementInput(x * 0.7071067811865476D - z * 0.7071067811865475D,
                    x * 0.7071067811865475D + z * 0.7071067811865476D);
            if (!canWalk(input.directionX(), input.directionZ())) {
                input = movementInput(x * 0.7071067811865476D + z * 0.7071067811865475D,
                        -x * 0.7071067811865475D + z * 0.7071067811865476D);
                if (!canWalk(input.directionX(), input.directionZ())) {
                    input = movementInput(x * 6.123233995736766E-17D - z,
                            x + z * 6.123233995736766E-17D);
                    if (!canWalk(input.directionX(), input.directionZ())) {
                        input = movementInput(x * 6.123233995736766E-17D + z,
                                -x + z * 6.123233995736766E-17D);
                        if (!canWalk(input.directionX(), input.directionZ())) {
                            return;
                        }
                    }
                }
            }
        }
        applyMovement(event, input, false);
    }

    private boolean startJump(MoveEvent event, double x, double z) {
        double length = Math.hypot(x, z);
        if (length < 0.001D) {
            return false;
        }
        MoveInput input = movementInput(x / length, z / length);
        if (!canWalk(input.directionX(), input.directionZ())
                && !canJump(input.directionX(), input.directionZ())) {
            return false;
        }
        applyMovement(event, input, true);
        jumping = true;
        jumpDirectionX = input.directionX();
        jumpDirectionZ = input.directionZ();
        return true;
    }

    private boolean jumpToward(MoveEvent event, double x, double z) {
        double length = Math.hypot(x, z);
        if (length < 0.001D) {
            return false;
        }
        MoveInput input = movementInput(x / length, z / length);
        if (!canJump(input.directionX(), input.directionZ())) {
            return false;
        }
        applyMovement(event, input, true);
        jumping = true;
        jumpDirectionX = input.directionX();
        jumpDirectionZ = input.directionZ();
        return true;
    }

    private static MoveInput movementInput(double x, double z) {
        Vec3 origin = mc.thePlayer.getPositionVector();
        Vec3 target = origin.addVector(x, 0, z);
        double dx = target.xCoord - origin.xCoord;
        double dz = target.zCoord - origin.zCoord;
        float yaw = MathHelper.wrapAngleTo180_float((float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F);
        float difference = MathHelper.wrapAngleTo180_float(yaw - mc.thePlayer.rotationYaw);
        float forward;
        float strafe;
        if (Math.abs(difference) <= 70.0F) {
            forward = 1.0F;
            strafe = 0.0F;
        } else if (Math.abs(difference) < 110.0F) {
            forward = 0.0F;
            strafe = difference < 0 ? 1.0F : -1.0F;
        } else {
            forward = -1.0F;
            strafe = 0.0F;
        }
        float direction = mc.thePlayer.rotationYaw;
        float strafeAngle = 90.0F;
        if (forward < 0) {
            direction += 180.0F;
            strafeAngle = -45.0F;
        } else if (forward > 0) {
            strafeAngle = 45.0F;
        }
        if (strafe > 0) {
            direction -= strafeAngle;
        }
        if (strafe < 0) {
            direction += strafeAngle;
        }
        double radians = direction * 0.0174532925199433D;
        return new MoveInput(forward, strafe, -Math.sin(radians), Math.cos(radians));
    }

    private static boolean isMovementKeyDown() {
        return mc.gameSettings.keyBindForward.isKeyDown() || mc.gameSettings.keyBindLeft.isKeyDown()
                || mc.gameSettings.keyBindBack.isKeyDown() || mc.gameSettings.keyBindRight.isKeyDown();
    }
}
