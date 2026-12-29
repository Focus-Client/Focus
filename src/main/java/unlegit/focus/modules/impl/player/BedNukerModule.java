package unlegit.focus.modules.impl.player;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.util.*;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.render.FadeEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.components.impl.BedNukerWhitelistComponent;
import unlegit.focus.components.impl.FadeComponent;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.player.RotationUtils;

import java.util.ArrayList;
import java.util.List;
import unlegit.focus.utilities.impl.render.Render2DUtils;

// I'm in fucking tears. this shit is so good and simple.
public class BedNukerModule extends Module {
    public BedNukerModule() {
        super("Bed Nuker", "Automatically nukes beds in the area", ModuleCategory.PLAYER);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.LEGIT);
    public static final NumberSetting breakRange = number("Break Range", 4.5, 3.0, 6.0, 0.5);
    public static final NumberSetting rotationSpeed = number("Rotation Speed", 8.0, 1.0, 10.0, 0.5);
    public static final BoolSetting swing = bool("Swing", true);
    public static final BoolSetting moveFix = bool("Move Fix", true);
    public static final BoolSetting whitelistOwn = bool("Whitelist Own", true);

    public enum Mode {
        LEGIT("Legit"), THROUGH_WALLS("Through Walls"), SURROUNDING("Surrounding");
        public final String name;

        Mode(String name) {
            this.name = name;
        }


        public String toString() {
            return name;
        }
    }

    private record Route(BlockPos pos, EnumFacing facing, Vec3 aim, double cost) {
    }

    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final double BED_SAMPLE_HEIGHT = 0.28;
    private static final double[] SAMPLE_OFFSETS = {0.2, 0.5, 0.8};
    private static final double PATH_STEP = 0.25;
    private static final double AIM_OVERSHOOT = 0.1;
    private static final double UNBREAKABLE = Double.POSITIVE_INFINITY;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final float BAR_WIDTH = 100.0f;
    private static final float BAR_THICKNESS = 3.0f;
    private static final float BAR_Y_OFFSET = 24.0f;

    private BlockPos bedPos;
    private BlockPos breakPos;
    private EnumFacing breakFacing;
    private Vec3 breakAim;
    private float shownProgress;
    private int scanCooldown;

    @EventLink
    public void onPreUpdate(PreUpdateEvent event) {
        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) {
            reset();
            return;
        }

        if (breakPos != null && mc.theWorld.isAirBlock(breakPos)) {
            shownProgress = 1.0f;
        }

        nuke();

        if (breakPos != null && !mc.theWorld.isAirBlock(breakPos)) {
            FadeComponent.fadeIn(this);
        } else {
            FadeComponent.fadeOut(this);
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        reset();
        FadeComponent.fadeOut(this);
    }

    @EventLink
    public void onFade(FadeEvent event) {
        if (mc.thePlayer == null) return;

        ScaledResolution resolution = new ScaledResolution(mc);
        Render2DUtils.drawProgressBar(
                shownProgress,
                resolution.getScaledWidth() / 2.0f,
                resolution.getScaledHeight() / 2.0f + BAR_Y_OFFSET,
                BAR_WIDTH,
                BAR_THICKNESS
        );
    }

    @Override
    public void onEnable() {
        reset();
        FadeComponent.fadeOut(this);
        super.onEnable();
    }

    @Override
    public void onDisable() {
        stopBreaking();
        reset();
        FadeComponent.fadeOut(this);
        super.onDisable();
    }

    public BlockPos getBreakPos() {
        return breakPos;
    }

    public BlockPos getBedPos() {
        return bedPos;
    }


    private void reset() {
        bedPos = null;
        breakPos = null;
        breakFacing = null;
        breakAim = null;
        scanCooldown = 0;
    }

    private void stopBreaking() {
        if (breakPos != null && mc.playerController != null) {
            mc.playerController.resetBlockRemoving();
        }


        breakPos = null;
        breakFacing = null;
        breakAim = null;
    }

    private void nuke() {
        if (!isValidBed(bedPos)) {
            stopBreaking();
            bedPos = null;

            if (scanCooldown-- <= 0) {
                scanCooldown = SCAN_INTERVAL_TICKS;
                bedPos = findNearestBed();
            }
        }

        if (bedPos == null) return;

        switch (mode.getValue()) {
            case THROUGH_WALLS -> nukeThroughWalls();
            case SURROUNDING -> nukeSurrounding();
            default -> nukeLegit();
        }
    }

    private void nukeThroughWalls() {
        Vec3 eye = eyes();
        BlockPos part = nearestPart(eye);
        Vec3 aim = new Vec3(part.getX() + 0.5, part.getY() + BED_SAMPLE_HEIGHT, part.getZ() + 0.5);

        setBreakTarget(part, facingTowards(eye, part), aim);
        rotateToAim();
        breakCurrent(breakFacing);
    }

    private void nukeSurrounding() {
        Vec3 eye = eyes();
        List<BlockPos> parts = bedParts(bedPos);
        List<BlockPos> surroundings = surroundings(parts);
        BlockPos target;

        if (isOpen(surroundings)) {
            target = nearestPart(eye);
        } else if (breakPos != null && surroundings.contains(breakPos) && !mc.theWorld.isAirBlock(breakPos)) {
            target = breakPos;
        } else {
            target = nearestSurrounding(eye, surroundings);
        }

        if (target == null) {
            stopBreaking();
            return;
        }

        setBreakTarget(target, facingTowards(eye, target), aimAt(target));
        rotateToAim();
        breakCurrent(breakFacing);
    }

    private void nukeLegit() {
        Vec3 eye = eyes();

        if (breakPos != null && !stillTargetable(eye)) {
            breakPos = null;
        }

        if (breakPos == null) {
            Route route = planRoute(eye);

            if (route == null) {
                stopBreaking();
                return;
            }

            setBreakTarget(route.pos(), route.facing(), route.aim());
        }

        rotateToAim();

        MovingObjectPosition hit = traceRotation(currentRotation(), breakRange.getValue());
        if (hit == null || !hit.getBlockPos().equals(breakPos)) return;

        breakFacing = hit.sideHit;
        breakCurrent(hit.sideHit);
    }

    private void rotateToAim() {
        RotationComponent.MoveFix fix = moveFix.getValue() ? RotationComponent.MoveFix.SILENT : RotationComponent.MoveFix.OFF;
        RotationComponent.setRotations(RotationUtils.getRotationsToVector(breakAim), rotationSpeed.getValue().floatValue(), fix);
    }

    private void setBreakTarget(BlockPos pos, EnumFacing facing, Vec3 aim) {
        boolean changed = !pos.equals(breakPos);

        breakPos = pos;
        breakFacing = facing;
        breakAim = aim;

        if (changed) {
            shownProgress = 0.0f;
        }
    }

    private void breakCurrent(EnumFacing facing) {
        if (mc.thePlayer.isUsingItem()) return;

        mc.playerController.onPlayerDamageBlock(breakPos, facing);

        if (swing.getValue()) {
            mc.thePlayer.swingItem();
        } else {
            PacketUtils.sendPacket(new C0APacketAnimation());
        }

        shownProgress = mc.theWorld.isAirBlock(breakPos) ? 1.0f : mc.playerController.curBlockDamageMP;
    }

    private boolean stillTargetable(Vec3 eye) {
        if (mc.theWorld.isAirBlock(breakPos) || breakAim == null) return false;

        MovingObjectPosition hit = trace(eye, overshoot(eye, breakAim));
        return hit != null
                && hit.getBlockPos().equals(breakPos)
                && eye.distanceTo(hit.hitVec) <= breakRange.getValue();
    }

    private Route planRoute(Vec3 eye) {
        List<BlockPos> parts = bedParts(bedPos);
        Route best = null;

        for (BlockPos part : parts) {
            for (double offsetX : SAMPLE_OFFSETS) {
                for (double offsetZ : SAMPLE_OFFSETS) {
                    Vec3 point = new Vec3(part.getX() + offsetX, part.getY() + BED_SAMPLE_HEIGHT, part.getZ() + offsetZ);
                    Route route = evaluate(eye, point, parts);

                    if (route != null && (best == null || route.cost() < best.cost())) {
                        best = route;
                    }
                }
            }
        }

        return best;
    }

    private Route evaluate(Vec3 eye, Vec3 point, List<BlockPos> bed) {
        MovingObjectPosition hit = trace(eye, point);
        if (hit == null) return null;

        BlockPos first = hit.getBlockPos();
        if (!bed.contains(first) && breakTicks(first) == UNBREAKABLE) return null;
        if (eye.distanceTo(hit.hitVec) > breakRange.getValue()) return null;

        double cost = pathCost(eye, point, bed);
        if (cost == UNBREAKABLE) return null;

        return new Route(first, hit.sideHit, hit.hitVec, cost);
    }

    private double pathCost(Vec3 eye, Vec3 point, List<BlockPos> bed) {
        Vec3 delta = point.subtract(eye);
        double length = delta.lengthVector();
        Vec3 direction = delta.normalize();

        BlockPos last = null;
        double cost = 0.0;

        for (double travelled = 0.0; travelled <= length; travelled += PATH_STEP) {
            BlockPos pos = new BlockPos(
                    eye.xCoord + direction.xCoord * travelled,
                    eye.yCoord + direction.yCoord * travelled,
                    eye.zCoord + direction.zCoord * travelled
            );

            if (pos.equals(last)) continue;
            last = pos;

            if (bed.contains(pos)) break;
            if (mc.theWorld.isAirBlock(pos)) continue;

            IBlockState state = mc.theWorld.getBlockState(pos);
            if (state.getBlock().getCollisionBoundingBox(mc.theWorld, pos, state) == null) continue;

            double ticks = breakTicks(pos);
            if (ticks == UNBREAKABLE) return UNBREAKABLE;

            cost += ticks;
        }

        return cost;
    }

    private double breakTicks(BlockPos pos) {
        if (isProtected(pos)) return UNBREAKABLE;

        Block block = mc.theWorld.getBlockState(pos).getBlock();
        float hardness = block.getPlayerRelativeBlockHardness(mc.thePlayer, mc.theWorld, pos);

        return hardness <= 0.0f ? UNBREAKABLE : Math.ceil(1.0 / hardness);
    }

    private boolean isProtected(BlockPos pos) {
        return whitelistOwn.getValue() && BedNukerWhitelistComponent.isWhitelisted(pos);
    }

    private boolean isBed(BlockPos pos) {
        return mc.theWorld.getBlockState(pos).getBlock() instanceof BlockBed;
    }

    private boolean isValidBed(BlockPos pos) {
        return pos != null
                && isBed(pos)
                && !isProtected(pos)
                && distanceToBlock(eyes(), pos) <= breakRange.getValue();
    }

    private List<BlockPos> bedParts(BlockPos pos) {
        IBlockState state = mc.theWorld.getBlockState(pos);
        EnumFacing facing = state.getValue(BlockBed.FACING);
        boolean head = state.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD;
        BlockPos other = pos.offset(head ? facing.getOpposite() : facing);

        return isBed(other) ? List.of(pos, other) : List.of(pos);
    }

    private List<BlockPos> surroundings(List<BlockPos> parts) {
        List<BlockPos> result = new ArrayList<>();

        for (BlockPos part : parts) {
            BlockPos[] neighbours = {part.up(), part.north(), part.south(), part.east(), part.west()};

            for (BlockPos neighbour : neighbours) {
                if (!parts.contains(neighbour) && !result.contains(neighbour)) {
                    result.add(neighbour);
                }
            }
        }

        return result;
    }

    private boolean isOpen(List<BlockPos> surroundings) {
        for (BlockPos pos : surroundings) {
            if (mc.theWorld.isAirBlock(pos)) return true;
        }

        return false;
    }

    private BlockPos nearestSurrounding(Vec3 eye, List<BlockPos> surroundings) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        for (BlockPos pos : surroundings) {
            if (mc.theWorld.isAirBlock(pos) || breakTicks(pos) == UNBREAKABLE) continue;

            double distance = distanceToBlock(eye, pos);
            if (distance > breakRange.getValue() || distance >= bestDistance) continue;

            bestDistance = distance;
            best = pos;
        }

        return best;
    }

    private Vec3 aimAt(BlockPos pos) {
        double height = isBed(pos) ? BED_SAMPLE_HEIGHT : 0.5;

        return new Vec3(pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5);
    }

    private BlockPos nearestPart(Vec3 eye) {
        List<BlockPos> parts = bedParts(bedPos);

        if (breakPos != null && parts.contains(breakPos) && isBed(breakPos)) {
            return breakPos;
        }

        BlockPos best = bedPos;
        double bestDistance = distanceToBlock(eye, bedPos);

        for (BlockPos part : parts) {
            double distance = distanceToBlock(eye, part);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = part;
            }
        }

        return best;
    }

    private BlockPos findNearestBed() {
        Vec3 eye = eyes();
        BlockPos origin = new BlockPos(mc.thePlayer);
        int radius = (int) Math.ceil(breakRange.getValue()) + 1;

        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!isValidBed(pos)) continue;

                    double distance = distanceToBlock(eye, pos);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos;
                    }
                }
            }
        }

        return best;
    }

    private Vec3 eyes() {
        return mc.thePlayer.getPositionEyes(1.0f);
    }

    private double distanceToBlock(Vec3 eye, BlockPos pos) {
        double dx = Math.max(Math.max(pos.getX() - eye.xCoord, 0.0), eye.xCoord - (pos.getX() + 1));
        double dy = Math.max(Math.max(pos.getY() - eye.yCoord, 0.0), eye.yCoord - (pos.getY() + 1));
        double dz = Math.max(Math.max(pos.getZ() - eye.zCoord, 0.0), eye.zCoord - (pos.getZ() + 1));

        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private EnumFacing facingTowards(Vec3 eye, BlockPos pos) {
        return EnumFacing.getFacingFromVector(
                (float) (eye.xCoord - (pos.getX() + 0.5)),
                (float) (eye.yCoord - (pos.getY() + 0.5)),
                (float) (eye.zCoord - (pos.getZ() + 0.5))
        );
    }

    private Vec3 overshoot(Vec3 from, Vec3 to) {
        Vec3 direction = to.subtract(from).normalize();

        return to.addVector(
                direction.xCoord * AIM_OVERSHOOT,
                direction.yCoord * AIM_OVERSHOOT,
                direction.zCoord * AIM_OVERSHOOT
        );
    }

    private MovingObjectPosition trace(Vec3 from, Vec3 to) {
        MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(from, to, false, false, false);

        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK ? hit : null;
    }

    private MovingObjectPosition traceRotation(float[] rotation, double distance) {
        Vec3 eye = eyes();

        float yaw = -rotation[0] * DEG_TO_RAD - (float) Math.PI;
        float pitch = -rotation[1] * DEG_TO_RAD;
        float cosYaw = MathHelper.cos(yaw);
        float sinYaw = MathHelper.sin(yaw);
        float cosPitch = -MathHelper.cos(pitch);
        float sinPitch = MathHelper.sin(pitch);

        Vec3 end = eye.addVector(sinYaw * cosPitch * distance, sinPitch * distance, cosYaw * cosPitch * distance);
        return trace(eye, end);
    }

    private float[] currentRotation() {
        return RotationComponent.rotations != null
                ? RotationComponent.rotations
                : new float[]{mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch};
    }
}