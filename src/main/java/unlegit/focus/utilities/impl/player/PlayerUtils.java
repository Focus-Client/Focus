package unlegit.focus.utilities.impl.player;

import lombok.NonNull;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockLiquid;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.modules.impl.player.AntiBotModule;
import unlegit.focus.utilities.Utility;
import unlegit.focus.utilities.impl.math.MathUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PlayerUtils extends Utility {

    private static final List<Entity> mutableTargetList = new ArrayList<>();
    private static final Pattern TEAM_COLOR_PATTERN = Pattern.compile("\u00a7(.).*\u00a7r");
    private static final HashMap<Integer, Integer> GOOD_POTIONS = new HashMap<Integer, Integer>() {{
        put(6, 1); // Instant Health
        put(10, 2); // Regeneration
        put(11, 3); // Resistance
        put(21, 4); // Health Boost
        put(22, 5); // Absorption
        put(23, 6); // Saturation
        put(5, 7); // Strength
        put(1, 8); // Speed
        put(8, 9); // Jump Boost
        put(12, 9); // Fire Resistance
        put(14, 10); // Invisibility
        put(3, 11); // Haste
        put(13, 12); // Water Breathing
    }};

    public static double reachDistance(EntityLivingBase living) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        AxisAlignedBB box = living.getEntityBoundingBox();
        double dx = Math.max(Math.max(box.minX - eyes.xCoord, 0.0), eyes.xCoord - box.maxX);
        double dy = Math.max(Math.max(box.minY - eyes.yCoord, 0.0), eyes.yCoord - box.maxY);
        double dz = Math.max(Math.max(box.minZ - eyes.zCoord, 0.0), eyes.zCoord - box.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static List<Entity> getNearestTargetList(double range) {
        mutableTargetList.clear();

        if (mc.theWorld == null || mc.thePlayer == null) {
            return mutableTargetList;
        }

        List<Entity> loaded = mc.theWorld.loadedEntityList;
        int size = loaded.size();
        for (int i = 0; i < size; i++) {
            Entity entity = loaded.get(i);
            if (entity == mc.thePlayer || entity.isDead || !(entity instanceof EntityLivingBase)) {
                continue;
            }
            if (((EntityLivingBase) entity).getHealth() <= 0) {
                continue;
            }
            if (mc.thePlayer.getDistanceToEntity(entity) > range) {
                continue;
            }
            if (!(entity instanceof EntityArmorStand) && !AntiBotModule.isBot(entity)) {
                mutableTargetList.add(entity);
            }
        }
        return mutableTargetList;
    }

    public static List<Entity> getNearestTargetList(double range, boolean includeTeammates) {
        mutableTargetList.clear();

        if (mc.theWorld == null || mc.thePlayer == null) {
            return mutableTargetList;
        }

        List<Entity> loaded = mc.theWorld.loadedEntityList;
        int size = loaded.size();
        for (int i = 0; i < size; i++) {
            Entity entity = loaded.get(i);
            if (entity == mc.thePlayer || entity.isDead || !(entity instanceof EntityLivingBase)) {
                continue;
            }
            if (((EntityLivingBase) entity).getHealth() <= 0) {
                continue;
            }
            if (mc.thePlayer.getDistanceToEntity(entity) > range) {
                continue;
            } if (isFriend((EntityLivingBase) entity) || (!includeTeammates && isTeammate((EntityLivingBase) entity))) {
                continue;
            }
            if (!(entity instanceof EntityArmorStand) && !AntiBotModule.isBot(entity)) {
                mutableTargetList.add(entity);
            }
        }
        return mutableTargetList;
    }

    public static Entity getNearestTarget(double range) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return null;
        }

        EntityPlayer best = null;
        double bestDistance = range;

        List<EntityPlayer> loaded = mc.theWorld.playerEntities;
        int size = loaded.size();
        for (int i = 0; i < size; i++) {
            EntityPlayer entity = loaded.get(i);

            if (entity == mc.thePlayer || entity.isDead || entity.getHealth() <= 0 || AntiBotModule.isBot(entity)) {
                continue;
            }

            double distance = mc.thePlayer.getDistanceToEntity(entity);

            if (distance <= bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    public static Entity getNearestTarget(double range, boolean includeTeammates) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return null;
        }

        EntityPlayer best = null;
        double bestDistance = range;

        List<EntityPlayer> loaded = mc.theWorld.playerEntities;
        int size = loaded.size();
        for (int i = 0; i < size; i++) {
            EntityPlayer entity = loaded.get(i);

            if (entity == mc.thePlayer || entity.isDead || entity.getHealth() <= 0 || AntiBotModule.isBot(entity)) {
                continue;
            }

            if (isFriend(entity) || (!includeTeammates && isTeammate(entity))) {
                continue;
            }

            double distance = mc.thePlayer.getDistanceToEntity(entity);

            if (distance <= bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    public static boolean isFriend(EntityLivingBase entity) {
        return entity != null && FriendUtils.isFriend(StringUtils.stripControlCodes(entity.getName()));
    }

    public static boolean isTeammate(EntityLivingBase entity) {
        if (mc.thePlayer == null || entity == mc.thePlayer || !(entity instanceof EntityPlayer)) {
            return false;
        }

        return inTeam(mc.thePlayer, entity) || hasSameStainedClayHelmet(mc.thePlayer, entity);
    }

    public static boolean hasNoArmor(EntityPlayer entityPlayer)
    {
        return entityPlayer.getTotalArmorValue() == 0;
    }

    public static boolean canSeeEntity(Entity entity) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        Vec3 targetPos = new Vec3(entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ);
        MovingObjectPosition result = mc.theWorld.rayTraceBlocks(eyes, targetPos, false, true, false);
        return result == null;
    }

    public static boolean inTeam(@NonNull ICommandSender entity0, @NonNull ICommandSender entity1) {
        String s = "\u00a7" + teamColor(entity0);

        return entity0.getDisplayName().getFormattedText().contains(s)
                && entity1.getDisplayName().getFormattedText().contains(s);
    }

    public static boolean isStainedClayHelmet(EntityLivingBase entity) {
        if (entity == null) {
            return false;
        }
        ItemStack helmet = entity.getEquipmentInSlot(4);
        return helmet != null && isStainedClayHelmet(helmet);
    }

    public static boolean isStainedClayHelmet(ItemStack stack) {
        if (stack == null) {
            return false;
        }
        Item item = stack.getItem();
        return item != null && item == Item.getItemFromBlock(Blocks.stained_hardened_clay);
    }

    public static boolean hasSameStainedClayHelmet(EntityLivingBase entity0, EntityLivingBase entity1) {
        if (!isStainedClayHelmet(entity0) || !isStainedClayHelmet(entity1)) {
            return false;
        }
        return entity0.getEquipmentInSlot(4).getMetadata() == entity1.getEquipmentInSlot(4).getMetadata();
    }

    private static @NonNull String teamColor(@NonNull ICommandSender player) {
        Matcher matcher = TEAM_COLOR_PATTERN.matcher(player.getDisplayName().getFormattedText());
        return matcher.find() ? matcher.group(1) : "f";
    }

    public static boolean isAwayFromPos(double x, double y, double z, double distance) {
        if (mc.thePlayer == null) {
            return false;
        }
        double dx = mc.thePlayer.posX - x;
        double dy = mc.thePlayer.posY - y;
        double dz = mc.thePlayer.posZ - z;
        return dx * dx + dy * dy + dz * dz >= distance * distance;
    }

    public static boolean isDiagonal() {
        float delta = mc.thePlayer.rotationYaw % 90;
        if (delta < 0) delta += 90;
        return delta > 20 && delta < 70 || (mc.gameSettings.keyBindLeft.isKeyDown() || mc.gameSettings.keyBindRight.isKeyDown());
    }

    public static Block blockRelativeToPlayer(double offsetX, double offsetY, double offsetZ) {
        return block(mc.thePlayer.posX + offsetX, mc.thePlayer.posY + offsetY, mc.thePlayer.posZ + offsetZ);
    }

    public static Block block(BlockPos blockPos) {
        return mc.theWorld.getBlockState(blockPos).getBlock();
    }

    public static Block block(double x, double y, double z) {
        return mc.theWorld.getBlockState(new BlockPos(x, y, z)).getBlock();
    }

    public static boolean isBlockUnder(double height) {
        return isBlockUnder(height, true);
    }

    public static boolean isBlockUnder(double height, boolean boundingBox) {
        if (boundingBox) {
            final AxisAlignedBB bb = mc.thePlayer.getEntityBoundingBox().offset(0, -height, 0);

            if (!mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, bb).isEmpty()) {
                return true;
            }
        } else {
            for (int offset = 0; offset < height; offset++) {
                if (blockRelativeToPlayer(0, -offset, 0).isFullBlock()) {
                    return true;
                }
            }
        }

        return false;
    }

    public static boolean isGroundWithin(double distance) {
        return !mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, mc.thePlayer.getEntityBoundingBox().offset(0.0, -distance, 0.0)).isEmpty();
    }

    public static Vec3 getPlacePossibility(double offsetX, double offsetY, double offsetZ) {
        return getPlacePossibility(offsetX, offsetY, offsetZ, null);
    }

    public static Vec3 getPlacePossibility(double offsetX, double offsetY, double offsetZ, Integer plane) {
        return getPlacePossibility(offsetX, offsetY, offsetZ, plane, false, false);
    }

    public static Vec3 getPlacePossibility(double offsetX, double offsetY, double offsetZ, Integer plane, boolean downwards, boolean avoidWalls) {
        final List<Vec3> possibilities = new ArrayList<>();
        final int range = (int) (6.0 + (Math.abs(offsetX) + Math.abs(offsetZ)));

        for (int x = -range; x <= range; ++x) {
            for (int y = -range; y <= range; ++y) {
                for (int z = -range; z <= range; ++z) {
                    final Block block = BlockUtils.blockRelativeToPlayer(x, y, z);

                    if (!block.isReplaceable(mc.theWorld, new BlockPos(mc.thePlayer.posX + x, mc.thePlayer.posY + y, mc.thePlayer.posZ + z))) {
                        for (int x2 = -1; x2 <= 1; x2 += 2)
                            possibilities.add(new Vec3(mc.thePlayer.posX + x + x2, mc.thePlayer.posY + y, mc.thePlayer.posZ + z));

                        for (int y2 = -1; y2 <= 1; y2 += 2)
                            possibilities.add(new Vec3(mc.thePlayer.posX + x, mc.thePlayer.posY + y + y2, mc.thePlayer.posZ + z));

                        for (int z2 = -1; z2 <= 1; z2 += 2)
                            possibilities.add(new Vec3(mc.thePlayer.posX + x, mc.thePlayer.posY + y, mc.thePlayer.posZ + z + z2));
                    }
                }
            }
        }

        possibilities.removeIf(vec3 -> mc.thePlayer.getDistance(vec3.xCoord, vec3.yCoord, vec3.zCoord) > 5
                || !(BlockUtils.block(vec3.xCoord, vec3.yCoord, vec3.zCoord).isReplaceable(mc.theWorld, new BlockPos(vec3.xCoord, vec3.yCoord, vec3.zCoord))));

        if (possibilities.isEmpty()) return null;

        if (plane != null) {
            possibilities.removeIf(vec3 -> Math.floor(vec3.yCoord + 1) != plane);
        }

        if (avoidWalls) {
            final int maxY = (int) Math.floor(mc.thePlayer.posY - 1 + offsetY + 1.0E-3);
            possibilities.removeIf(vec3 -> (int) Math.floor(vec3.yCoord) > maxY);
        }

        possibilities.sort(Comparator.comparingDouble(vec3 -> {
            final double d0 = (mc.thePlayer.posX + offsetX) - vec3.xCoord;
            final double d1 = (mc.thePlayer.posY - 1 + offsetY) - vec3.yCoord;
            final double d2 = (mc.thePlayer.posZ + offsetZ) - vec3.zCoord;
            return MathHelper.sqrt_double(d0 * d0 + d1 * d1 + d2 * d2);
        }));

        if (!avoidWalls) {
            return possibilities.isEmpty() ? null : possibilities.get(0);
        }

        for (Vec3 candidate : possibilities) {
            if (getEnumFacing(candidate, downwards, true) != null) {
                return candidate;
            }
        }

        return null;
    }

    public static EnumFacingUtils getEnumFacing(final Vec3 position) {
        return getEnumFacing(position, false, false);
    }

    public static EnumFacingUtils getEnumFacing(final Vec3 position, boolean downwards) {
        return getEnumFacing(position, downwards, false);
    }

    public static EnumFacingUtils getEnumFacing(final Vec3 position, boolean downwards, boolean avoidWalls) {
        List<EnumFacingUtils> possibleFacings = new ArrayList<>();

        int posX = (int) Math.floor(position.xCoord);
        int posY = (int) Math.floor(position.yCoord);
        int posZ = (int) Math.floor(position.zCoord);

        checkAndAddFacing(possibleFacings, posX, posY, posZ - 1, EnumFacing.SOUTH, 0, 0, -1, avoidWalls);
        checkAndAddFacing(possibleFacings, posX, posY, posZ + 1, EnumFacing.NORTH, 0, 0, 1, avoidWalls);
        checkAndAddFacing(possibleFacings, posX - 1, posY, posZ, EnumFacing.EAST, -1, 0, 0, avoidWalls);
        checkAndAddFacing(possibleFacings, posX + 1, posY, posZ, EnumFacing.WEST, 1, 0, 0, avoidWalls);

        if (!possibleFacings.isEmpty()) {
            double jitter = (ThreadLocalRandom.current().nextDouble() - 0.5) * 30.0;
            float currentYaw = (RotationComponent.rotations != null ? RotationComponent.rotations[0] : mc.thePlayer.rotationYaw) % 360 + 90 + (float) jitter;

            possibleFacings.sort(Comparator.comparingDouble(enumFacing -> {
                double facingAngle = Math.toDegrees(Math.atan2(
                        enumFacing.getOffset().zCoord,
                        enumFacing.getOffset().xCoord
                )) % 360;

                return Math.abs(MathUtils.wrappedDifference(facingAngle, currentYaw));
            }));

            if (possibleFacings.size() > 1 && ThreadLocalRandom.current().nextDouble() < 0.25) {
                return possibleFacings.get(1);
            }

            return possibleFacings.get(0);
        }

        if (checkBlock(posX, posY - 1, posZ)) {
            return new EnumFacingUtils(EnumFacing.UP, new Vec3(0, -1, 0));
        } else if (downwards && checkBlock(posX, posY + 1, posZ)) {
            return new EnumFacingUtils(EnumFacing.DOWN, new Vec3(0, 1, 0));
        }

        return null;
    }

    private static void checkAndAddFacing(List<EnumFacingUtils> list, int x, int y, int z, EnumFacing facing, int offX, int offY, int offZ, boolean avoidWalls) {
        if (!checkBlock(x, y, z)) return;
        if (avoidWalls && checkBlock(x, y + 1, z)) return;
        list.add(new EnumFacingUtils(facing, new Vec3(offX, offY, offZ)));
    }

    private static boolean checkBlock(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return !BlockUtils.block(x, y, z).isReplaceable(mc.theWorld, pos);
    }

    public static boolean isGoodPotion(final int id) {
        return GOOD_POTIONS.containsKey(id);
    }

    public static boolean onLiquid() {
        boolean onLiquid = false;
        final AxisAlignedBB playerBB = mc.thePlayer.getEntityBoundingBox();
        final WorldClient world = mc.theWorld;
        final int y = (int) playerBB.offset(0.0, -0.01, 0.0).minY;
        for (int x = MathHelper.floor_double(playerBB.minX); x < MathHelper.floor_double(playerBB.maxX) + 1; ++x) {
            for (int z = MathHelper.floor_double(playerBB.minZ); z < MathHelper.floor_double(playerBB.maxZ) + 1; ++z) {
                final Block block = world.getBlockState(new BlockPos(x, y, z)).getBlock();
                if (block != null && !(block instanceof BlockAir)) {
                    if (!(block instanceof BlockLiquid)) {
                        return false;
                    }
                    onLiquid = true;
                }
            }
        }
        return onLiquid;
    }

    public static boolean inLiquid() {
        return mc.thePlayer.isInWater() || mc.thePlayer.isInLava();
    }
}
