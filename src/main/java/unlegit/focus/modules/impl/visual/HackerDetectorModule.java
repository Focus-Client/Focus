package unlegit.focus.modules.impl.visual;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.DataWatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.*;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.server.*;
import net.minecraft.util.*;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.client.TickEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.player.HackerTrackerUtils.*;
import unlegit.focus.utilities.impl.player.HackerTrackerUtils.Timer;
import unlegit.focus.utilities.intefaces.IMinecraft;

import java.util.*;

public final class HackerDetectorModule extends Module implements IMinecraft {

    public enum Check {
        VELOCITY("Velocity"),
        AUTOBLOCK("Auto-Block"),
        FASTUSE("Fast Use"),
        INVENTORY("Inventory"),
        ROTATION("Rotation"),
        NOSLOW("NoSlow"),
        NUKER("Nuker"),
        SCAFFOLD("Scaffold"),
        SPRINT("Sprint"),
        FRICTION("Friction");

        private final String label;

        Check(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private static final long PENDING_WINDOW = 400L;
    private static final long SWING_WINDOW = 300L;
    private static final long DAMAGE_WINDOW = 1800L;
    private static final double ATTACK_RANGE = 33.64D;
    private static final double VIEW_RANGE = 9216.0D;
    private static final double DROP_RANGE = 0.45D;

    private static final Map<EntityPlayer, TrackedPlayer> PLAYERS = new HashMap<>();
    private static final Map<String, Flag> FLAGS = new LinkedHashMap<>();
    private static final Set<String> ANNOUNCED = new HashSet<>();

    public static final BoolSetting velocity = bool("Velocity", true);
    public static final BoolSetting autoBlock = bool("Auto Block", true);
    public static final BoolSetting fastUse = bool("Fast Use", true);
    public static final BoolSetting inventory = bool("Inventory", true);
    public static final BoolSetting rotation = bool("Rotation", true);
    public static final BoolSetting noSlow = bool("NoSlow", true);
    public static final BoolSetting nuker = bool("Nuker", true);
    public static final BoolSetting scaffold = bool("Scaffold", true);
    public static final BoolSetting sprint = bool("Sprint", true);
    public static final BoolSetting friction = bool("Friction", true);

    private final List<PendingVelocity> pending = new ArrayList<>();

    public HackerDetectorModule() {
        super("Hacker Detector", "Flags players for suspected cheats.", ModuleCategory.VISUAL);
    }

    public static boolean isFlagged(EntityPlayer player) {
        return player != null && FLAGS.containsKey(key(player));
    }

    private static String key(EntityPlayer player) {
        return player.getGameProfile().getName().toLowerCase(Locale.ROOT);
    }

    private static void runOnMain(Runnable task) {
        if (mc.isCallingFromMinecraftThread()) {
            task.run();
        } else {
            mc.addScheduledTask(task);
        }
    }

    private static boolean enabled(Check check) {
        return switch (check) {
            case VELOCITY -> velocity.getValue();
            case AUTOBLOCK -> autoBlock.getValue();
            case FASTUSE -> fastUse.getValue();
            case INVENTORY -> inventory.getValue();
            case ROTATION -> rotation.getValue();
            case NOSLOW -> noSlow.getValue();
            case NUKER -> nuker.getValue();
            case SCAFFOLD -> scaffold.getValue();
            case SPRINT -> sprint.getValue();
            case FRICTION -> friction.getValue();
        };
    }

    private static int threshold(Check check) {
        return switch (check) {
            case VELOCITY -> 4;
            case AUTOBLOCK -> 2;
            case FASTUSE -> 6;
            case INVENTORY -> 6;
            case ROTATION -> 1;
            case NOSLOW -> 4;
            case NUKER -> 6;
            case SCAFFOLD -> 3;
            case SPRINT -> 5;
            case FRICTION -> 5;
        };
    }

    private static void flag(TrackedPlayer player, Check check, float amount) {
        if (!enabled(check)) {
            return;
        }

        String key = key(player.entity);

        if (FLAGS.containsKey(key)) {
            return;
        }

        float level = player.violations.getOrDefault(check, 0.0F) + amount;
        player.violations.put(check, level);

        if (level >= threshold(check)) {
            player.flagged = true;
            FLAGS.put(key, new Flag(player.name, check));
        }
    }

    @EventLink
    public void onTick(TickEvent event) {
        refresh();

        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        for (TrackedPlayer player : new ArrayList<>(PLAYERS.values())) {
            updateMovement(player);
            collidingBelow(player);

            if (velocity.getValue()) {
                player.decay(Check.VELOCITY, 0.985F);
            }

            if (sprint.getValue()) {
                sprintCheck(player);
            }

            if (rotation.getValue()) {
                rotationCheck(player);
            }

            if (noSlow.getValue()) {
                noSlowCheck(player);
            }

            if (friction.getValue()) {
                frictionCheck(player);
            }

            ScaffoldData scaffoldData = player.peek(ScaffoldData.class);

            if (scaffoldData != null) {
                long idle = System.currentTimeMillis() - scaffoldData.rotationTimer.getLast();

                if (idle > 400L) {
                    scaffoldData.buffer = Math.max(0.0F, scaffoldData.buffer * 0.99825001F - 0.00052499998F);
                }
            }

            FastUseData fastData = player.peek(FastUseData.class);

            if (fastData != null) {
                fastData.buffer = Math.max(0.0F, fastData.buffer - 0.25F);
                processPendingFastUse(player);
            }
        }

        announce();
    }

    private void announce() {
        for (Flag flag : new ArrayList<>(FLAGS.values())) {
            if (ANNOUNCED.add(flag.key)) {
                NotificationComponent.pop(getLabel(), "\u00a7c" + flag.name + " \u00a77flagged for " + flag.check.getLabel() + ".");
                break;
            }
        }

        String suffix = FLAGS.isEmpty() ? null : String.valueOf(FLAGS.size());

        if (!Objects.equals(suffix, getSuffix())) {
            setSuffix(suffix);
        }
    }

    private static boolean isNearby(EntityPlayer player) {
        return player != null && !player.isDead && player.getHealth() > 0.0F && mc.theWorld != null
                && player.worldObj == mc.theWorld && player.getDistanceSqToEntity(mc.thePlayer) < VIEW_RANGE;
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        Packet<?> packet = event.getPacket();
        runOnMain(() -> handleServerPacket(packet));
    }

    private void handleServerPacket(Packet<?> packet) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }

        refresh();

        if (packet instanceof S14PacketEntity move) {
            TrackedPlayer player = PLAYERS.get(move.getEntity(mc.theWorld));

            if (player != null) {
                onMove(player, move);
            }
        } else if (packet instanceof S18PacketEntityTeleport teleport) {
            TrackedPlayer player = PLAYERS.get(mc.theWorld.getEntityByID(teleport.getEntityId()));

            if (player != null) {
                onTeleport(player, teleport);
            }
        } else if (packet instanceof S1CPacketEntityMetadata metadata) {
            TrackedPlayer player = PLAYERS.get(mc.theWorld.getEntityByID(metadata.getEntityId()));

            if (player != null) {
                onMetadata(player, metadata);
            }
        } else if (packet instanceof S04PacketEntityEquipment equipment) {
            TrackedPlayer player = PLAYERS.get(mc.theWorld.getEntityByID(equipment.getEntityID()));

            if (player != null) {
                onEquipment(player, equipment);
            }
        } else if (packet instanceof S0BPacketAnimation animation) {
            TrackedPlayer player = PLAYERS.get(mc.theWorld.getEntityByID(animation.getEntityID()));

            if (player != null) {
                onAnimation(player, animation);
            }
        } else if (packet instanceof S25PacketBlockBreakAnim breakAnim) {
            TrackedPlayer player = PLAYERS.get(mc.theWorld.getEntityByID(breakAnim.getBreakerId()));

            if (player != null) {
                onBlockBreak(player, breakAnim);
            }
        } else if (packet instanceof S19PacketEntityStatus status) {
            TrackedPlayer player = PLAYERS.get(status.getEntity(mc.theWorld));

            if (player != null) {
                onEntityStatus(player, status);
            }
        } else if (packet instanceof S23PacketBlockChange blockChange) {
            onBlockChange(blockChange);
        } else if (packet instanceof S0EPacketSpawnObject spawn) {
            onItemSpawn(spawn);
        } else if (packet instanceof S02PacketChat chat) {
            onChat(chat);
        }
    }

    @EventLink
    public void onClientPacket(ClientPacketEvent event) {
        if (mc.theWorld == null || !(event.getPacket() instanceof C02PacketUseEntity use)
                || use.getAction() != C02PacketUseEntity.Action.ATTACK) {
            return;
        }

        Entity target = use.getEntityFromWorld(mc.theWorld);

        if (target instanceof EntityPlayer player) {
            runOnMain(() -> pending.add(new PendingVelocity(player)));
        }
    }

    private void onMove(TrackedPlayer player, S14PacketEntity packet) {
        player.recordMovementTime();

        boolean rotated = packet.func_149060_h();
        float yaw = rotated ? packet.func_149066_f() * 360.0F / 256.0F : player.yaw;
        float pitch = rotated ? packet.func_149063_g() * 360.0F / 256.0F : player.pitch;
        double x = (player.entity.serverPosX + packet.func_149062_c()) / 32.0D;
        double y = (player.entity.serverPosY + packet.func_149061_d()) / 32.0D;
        double z = (player.entity.serverPosZ + packet.func_149064_e()) / 32.0D;

        player.updatePosition(x, y, z);
        player.updateRotation(yaw, pitch, rotated);
        player.previousOnGround = player.onGround;
        player.onGround = packet.getOnGround();

        if (scaffold.getValue() && rotated) {
            onLookChange(player);
        }

        if (velocity.getValue() && player.peek(VelocityData.class) != null) {
            processVelocity(player);
        }

        if (nuker.getValue()) {
            player.decay(Check.NUKER, 0.99F);
        }
    }

    private void onTeleport(TrackedPlayer player, S18PacketEntityTeleport packet) {
        player.recordMovementTime();
        float yaw = packet.getYaw() * 360.0F / 256.0F;
        float pitch = packet.getPitch() * 360.0F / 256.0F;
        player.updatePosition(packet.getX() / 32.0D, packet.getY() / 32.0D, packet.getZ() / 32.0D);
        player.updateRotation(yaw, pitch, true);
        player.previousOnGround = player.onGround;
        player.onGround = packet.getOnGround();

        if (scaffold.getValue()) {
            onLookChange(player);
        }

        if (velocity.getValue() && player.peek(VelocityData.class) != null) {
            processVelocity(player);
        }
    }

    private void onLookChange(TrackedPlayer player) {
        float delta = Math.abs(MathHelper.wrapAngleTo180_float(player.deltaYaw)) + Math.abs(player.deltaPitch);
        ScaffoldData data = player.peek(ScaffoldData.class);

        if (data != null && delta > 100.0F) {
            data.lastRotationDelta = delta;
            data.rotationTimer.reset();
            data.lastRotationTimer.reset();
        }
    }

    private void onMetadata(TrackedPlayer player, S1CPacketEntityMetadata packet) {
        List<DataWatcher.WatchableObject> objects = packet.func_149376_c();

        if (objects == null) {
            return;
        }

        player.onMetadata(objects);

        if (autoBlock.getValue()) {
            autoBlockCheck(player);
        }

        if (fastUse.getValue()) {
            FastUseData data = player.peek(FastUseData.class);

            if (data != null && !player.usingItem) {
                data.pending.clear();
            }
        }

        if (noSlow.getValue()) {
            noSlowCheck(player);
        }
    }

    private void onEquipment(TrackedPlayer player, S04PacketEntityEquipment packet) {
        if (packet.getEquipmentSlot() != 0) {
            return;
        }

        ScaffoldData data = player.data(ScaffoldData.class, ScaffoldData::new);
        ItemStack previous = data.heldStack;
        ItemStack current = packet.getItemStack();
        data.heldStack = current;

        if (!data.initializedEquipment) {
            data.initializedEquipment = true;
            return;
        }

        if (previous != null && previous.getItem() instanceof ItemBlock) {
            return;
        }

        if (current == null || !(current.getItem() instanceof ItemBlock)) {
            return;
        }

        data.swapTimer.reset();

        if (scaffold.getValue()) {
            scaffoldPatternCheck(player, data);
        }
    }

    private void onAnimation(TrackedPlayer player, S0BPacketAnimation packet) {
        if (packet.getAnimationType() != 0) {
            return;
        }

        player.swingTimer.reset();

        if (fastUse.getValue()) {
            fastUseCheck(player);
        }
    }

    private void onBlockBreak(TrackedPlayer player, S25PacketBlockBreakAnim packet) {
        if (!nuker.getValue()) {
            return;
        }

        if (packet.getProgress() == -1) {
            player.decay(Check.NUKER, 0.2F);
            return;
        }

        BlockPos pos = packet.getPosition();
        IBlockState above = mc.theWorld.getBlockState(pos.offset(EnumFacing.UP));

        if (above.getBlock().isFullBlock()) {
            return;
        }

        if (!hasSupport(pos, false)) {
            flag(player, Check.NUKER, 1.0F);
        }
    }

    private boolean hasSupport(BlockPos pos, boolean recursive) {
        for (EnumFacing facing : EnumFacing.values()) {
            BlockPos adjacent = pos.offset(facing);
            Block block = mc.theWorld.getBlockState(adjacent).getBlock();

            if (block.isFullBlock()) {
                return true;
            }

            if (!recursive && hasSupport(adjacent, true)) {
                return true;
            }
        }

        return false;
    }

    private void onEntityStatus(TrackedPlayer player, S19PacketEntityStatus packet) {
        if (packet.getOpCode() != 2) {
            return;
        }

        player.damageTimer.reset();

        if (velocity.getValue() && player.peek(VelocityData.class) != null) {
            beginVelocity(player);
        }
    }

    private void onBlockChange(S23PacketBlockChange packet) {
        if (!scaffold.getValue()) {
            return;
        }

        BlockPos pos = packet.getBlockPosition();

        if (mc.theWorld.isAirBlock(pos) || !packet.getBlockState().getBlock().isFullBlock()) {
            return;
        }

        for (TrackedPlayer player : new ArrayList<>(PLAYERS.values())) {
            double dx = player.x - (pos.getX() + 0.5D);
            double dz = player.z - (pos.getZ() + 0.5D);

            if (player.y >= pos.getY() && player.y - pos.getY() < 2.0D && dx * dx + dz * dz < 6.0D) {
                scaffoldPlacement(player, packet);
            }
        }
    }

    private void onItemSpawn(S0EPacketSpawnObject packet) {
        if (packet.getType() != 2) {
            return;
        }

        TrackedPlayer dropper = null;
        double x = packet.getX() / 32.0D;
        double y = packet.getY() / 32.0D;
        double z = packet.getZ() / 32.0D;
        double best = DROP_RANGE;

        for (TrackedPlayer candidate : PLAYERS.values()) {
            double hand = candidate.y - 0.3D + candidate.entity.getEyeHeight() - 0.275D;
            double distance = Math.hypot(x - candidate.x, z - candidate.z) + Math.abs(y - hand) * 0.5D;

            if (distance < best) {
                best = distance;
                dropper = candidate;
            }
        }

        if (dropper == null) {
            return;
        }

        if (inventory.getValue()) {
            flag(dropper, Check.INVENTORY, 1.0F);
        }

        TimingData data = dropper.data(TimingData.class, TimingData::new);

        if (!data.timer.hasElapsed(20L)) {
            data.pending++;
        }

        data.timer.reset();

        if (inventory.getValue()) {
            TimingData timing = dropper.peek(TimingData.class);

            while (timing != null && timing.pending >= 1) {
                flag(dropper, Check.INVENTORY, 1.0F);
                timing.pending--;
            }
        }
    }

    private void onChat(S02PacketChat packet) {
        if (packet.getType() == 2 || packet.getChatComponent() == null) {
            return;
        }

        String message = packet.getChatComponent().getUnformattedText();

        if (message == null || message.length() > 160) {
            return;
        }

        String lower = message.toLowerCase();

        if (!lower.contains("ping") && !lower.contains("connection") && !lower.contains("server")) {
            return;
        }
    }

    private void refresh() {
        if (mc.theWorld == null || mc.thePlayer == null) {
            PLAYERS.clear();
            return;
        }

        List<EntityPlayer> players = new ArrayList<>(mc.theWorld.playerEntities);
        Map<EntityPlayer, TrackedPlayer> next = new HashMap<>(players.size());

        for (EntityPlayer player : players) {
            if (player == mc.thePlayer || player.isDead || player.getHealth() <= 0.0F) {
                continue;
            }

            TrackedPlayer tracked = PLAYERS.get(player);

            if (tracked == null) {
                tracked = new TrackedPlayer(player);
            }

            next.put(player, tracked);
        }

        PLAYERS.clear();
        PLAYERS.putAll(next);
    }

    private void updateMovement(TrackedPlayer player) {
        EntityPlayer entity = player.entity;
        player.updatePosition(entity.posX, entity.posY, entity.posZ);
        player.updateRotation(entity.rotationYaw, entity.rotationPitch, true);
        player.sneaking = entity.isSneaking();
        player.sprinting = entity.isSprinting();
        player.usingItem = entity.isUsingItem();
    }

    private void collidingBelow(TrackedPlayer player) {
        AxisAlignedBB box = new AxisAlignedBB(player.x - 0.3D, player.y, player.z - 0.3D,
                player.x + 0.3D, player.y + 1.8D, player.z + 0.3D).expand(0.15D, 0.0125D, 0.15D);
        player.previouslyCollidingBelow = player.collidingBelow;
        player.collidingBelow = Collisions.below(mc.theWorld, mc.thePlayer, box, player.y);
    }

    private void sprintCheck(TrackedPlayer player) {
        SprintData data = player.data(SprintData.class, SprintData::new);

        if (!player.sprinting || player.entity.isRiding()) {
            data.sprintTicks = 0;
            data.buffer = 0.0F;
            return;
        }

        double direction = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));
        float difference = Math.abs(MathHelper.wrapAngleTo180_float(player.yaw - (float) direction));

        if (data.sprintTicks++ >= 4 && player.motionY == 0.0D && player.horizontalSpeed < 0.75D
                && player.previousHorizontalSpeed < 0.75D && player.horizontalSpeed > 0.1D) {
            if (difference > 46.0F) {
                data.buffer += difference / 180.0F * (0.300000011920929F * player.horizontalSpeed + 1.0F);

                if (data.buffer > 3.95F) {
                    data.buffer /= 1.2F;
                    flag(player, Check.SPRINT, 1.0F);
                }

                return;
            }

            data.buffer *= 0.2F;
        }

        data.buffer = Math.max(0.0F, data.buffer - 1.0F);
    }

    private void rotationCheck(TrackedPlayer player) {
        if (Math.abs(player.pitch) > 90.0F) {
            flag(player, Check.ROTATION, 1.0F);
        }
    }

    private void autoBlockCheck(TrackedPlayer player) {
        ItemStack stack = player.entity.getHeldItem();
        Integer grace = null;

        if (stack != null) {
            Item item = stack.getItem();

            if (item == Items.bow) {
                grace = 4;
            } else if (item != null && (item.getClass() == ItemSword.class || item instanceof ItemFood
                    || item.getClass() == ItemPotion.class && !ItemPotion.isSplash(stack.getMetadata()))) {
                grace = 1;
            }
        }

        AutoBlockData data = player.data(AutoBlockData.class, AutoBlockData::new);

        if (grace != null && grace < player.itemUseTicks) {
            data.buffer++;

            if (data.buffer > 2.0F) {
                data.buffer = 0.0F;
                flag(player, Check.AUTOBLOCK, 1.0F);
            }
        } else {
            data.buffer = Math.max(0.0F, data.buffer - 0.1F);
        }
    }

    private void noSlowCheck(TrackedPlayer player) {
        if (!player.usingItem || player.useTicks < 2 || !player.sprinting) {
            return;
        }

        ItemStack stack = player.entity.getHeldItem();

        if (stack != null && stack.getItem() != null && stack.getItem().getClass() == ItemSword.class) {
            flag(player, Check.NOSLOW, 1.0F);
        }
    }

    private void fastUseCheck(TrackedPlayer player) {
        if (!player.usingItem) {
            return;
        }

        ItemStack stack = player.entity.getHeldItem();

        if (stack == null || stack.getItem() == null) {
            return;
        }

        Item item = stack.getItem();

        if (item != Items.bow && item.getClass() != ItemSword.class && !(item instanceof ItemFood)
                && !(item.getClass() == ItemPotion.class && !ItemPotion.isSplash(stack.getMetadata()))) {
            return;
        }

        FastUseData data = player.data(FastUseData.class, FastUseData::new);

        if (data.pending.size() < 4) {
            data.pending.add(new Timer());
        }
    }

    private void processPendingFastUse(TrackedPlayer player) {
        FastUseData data = player.peek(FastUseData.class);

        if (data == null || data.pending.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        Iterator<Timer> iterator = data.pending.iterator();
        long swingAge = now - player.swingTimer.getLast();

        while (iterator.hasNext()) {
            Timer sample = iterator.next();

            if (!sample.hasElapsed(PENDING_WINDOW)) {
                continue;
            }

            if (player.swingTimer.hasElapsed(SWING_WINDOW) || swingAge > now - sample.getLast()) {
                iterator.remove();
                data.buffer = Math.max(0.0F, data.buffer - 0.5F);
                continue;
            }

            iterator.remove();

            if (data.buffer++ > 1.0F) {
                data.buffer = 0.0F;
                flag(player, Check.FASTUSE, 1.0F);
            }
        }
    }

    private void frictionCheck(TrackedPlayer player) {
        double speed = Math.hypot(player.motionX, player.motionZ);
        FrictionState state = FrictionState.of(player);

        if (speed <= 0.001D) {
            return;
        }

        double direction = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));

        if (direction < 0.0D) {
            direction += 360.0D;
        }

        if (state.sample != null) {
            boolean tracked = speed >= 0.43D * state.sample.speed && speed >= 0.1D && speed <= 1.39D
                    && (state.sample.ticks < 5 || Math.abs(MathHelper.wrapAngleTo180_float(player.yaw - state.sample.yaw)) <= 10.0F)
                    && Math.abs(MathHelper.wrapAngleTo180_float((float) direction - state.sample.direction)) <= 18.5F;

            if (tracked) {
                if (++state.sample.ticks >= 4) {
                    state.sample = null;
                    flag(player, Check.FRICTION, 1.0F);
                }

                return;
            }

            state.sample = null;
        }

        double raw = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));

        if (raw < 0.0D) {
            raw += 360.0D;
        }

        float directionNow = (float) raw;

        if (Math.abs(MathHelper.wrapAngleTo180_float(player.yaw - state.previousYaw)) > 105.0F
                && speed < 1.0D && Math.abs(MathHelper.wrapAngleTo180_float(directionNow - state.direction)) < 17.35F) {
            state.sample = new Sample(directionNow, speed, player.yaw);
        }

        state.direction = directionNow;
    }

    private void scaffoldPlacement(TrackedPlayer player, S23PacketBlockChange packet) {
        ScaffoldPlacementData data = player.data(ScaffoldPlacementData.class, ScaffoldPlacementData::new);
        boolean sneaking = player.entity.isSneaking();

        if (data.sneaking == null || sneaking != data.sneaking) {
            data.sneaking = sneaking;

            if (sneaking) {
                data.sneakTimer.reset();
            }
        }

        if (!isAtEdge(player) || !sneaking) {
            return;
        }

        data.positions.addLast(packet.getBlockPosition());

        while (data.positions.size() > 4) {
            data.positions.pollFirst();
        }

        data.placementTimer.reset();

        if (!hasPattern(data)) {
            return;
        }

        if (!data.placementTimer.hasElapsed(240L) && !data.sneakTimer.hasElapsed(420L)) {
            data.buffer++;

            if (data.buffer > 2.0F) {
                data.buffer = 0.0F;
                flag(player, Check.SCAFFOLD, 1.0F);
            }
        } else {
            player.decay(Check.SCAFFOLD, 0.95F);
            data.buffer = Math.max(0.0F, data.buffer - 0.1F);
        }
    }

    private boolean hasPattern(ScaffoldPlacementData data) {
        if (data.positions.size() < 4) {
            return false;
        }

        BlockPos previous = null;
        EnumFacing first = null;
        EnumFacing second = null;
        int index = 0;

        for (BlockPos position : data.positions) {
            if (previous == null) {
                previous = position;
                continue;
            }

            int dx = position.getX() - previous.getX();
            int dz = position.getZ() - previous.getZ();

            if (position.getY() != previous.getY()) {
                return false;
            }

            EnumFacing direction;

            if (dx == 1 && dz == 0) {
                direction = EnumFacing.EAST;
            } else if (dx == -1 && dz == 0) {
                direction = EnumFacing.WEST;
            } else if (dz == 1 && dx == 0) {
                direction = EnumFacing.SOUTH;
            } else if (dz == -1 && dx == 0) {
                direction = EnumFacing.NORTH;
            } else {
                return false;
            }

            if (first == null) {
                first = direction;
            } else if (second == null) {
                if (first.getAxis() == direction.getAxis()) {
                    return false;
                }

                second = direction;
            } else if (direction != ((index & 1) == 0 ? first : second)) {
                return false;
            } else {
                index++;
            }

            previous = position;
        }

        return true;
    }

    private void scaffoldPatternCheck(TrackedPlayer player, ScaffoldData data) {
        long now = System.currentTimeMillis();
        long swapAge = now - data.swapTimer.getLast();
        long rotationAge = now - data.lastRotationTimer.getLast();
        long difference = Math.abs(swapAge - rotationAge);

        if (data.lastRotationDelta <= (difference < 132L ? 124.5F : 167.5F)) {
            return;
        }

        long time = (long) (Math.min(180.0F, data.lastRotationDelta) * 1.3F);

        if (player.pitch > 80.0F) {
            time += 360L;
        } else {
            time += 260L;
        }

        if (difference < 132L) {
            time += difference < 75L ? 275L : 135L;
        }

        if (player.previousMotionY != 0.0D) {
            time += 100L;
        }

        if (data.rotationTimer.hasElapsed(time)) {
            player.decay(Check.SCAFFOLD, 0.991F);
            data.buffer = Math.max(0.0F, 0.96249998F * data.buffer - 0.01125F);
            return;
        }

        double multiplier = 0.2D;

        if (player.collidingBelow) {
            double direction = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));

            if (direction < 0.0D) {
                direction += 360.0D;
            }

            float distance = Math.abs(MathHelper.wrapAngleTo180_float(player.yaw - (float) direction));

            if (distance < 120.0F) {
                data.buffer = Math.max(0.0F, 0.97250003F * data.buffer - 0.00825F);
                return;
            }

            multiplier = distance <= 160.0F ? 1.0D : distance / 180.0D * 0.5D + 1.0D;
        }

        multiplier *= player.y == (double) (int) player.y ? 1.2D : 0.75D;

        if (difference < 132L) {
            multiplier *= 2.0D;
        }

        data.rotationTimer.reset();
        float scaled = (float) (multiplier * 15.0D);
        data.buffer = (scaled * 0.064999998F + 1.0F) * data.buffer + scaled * 0.029999999F;

        if (data.buffer > 3.3499999F) {
            data.buffer = 0.0F;
            flag(player, Check.SCAFFOLD, 1.0F);
        }
    }

    private boolean isAtEdge(TrackedPlayer player) {
        int x = MathHelper.floor_double(player.x);
        int z = MathHelper.floor_double(player.z);
        BlockPos below = new BlockPos(x, MathHelper.floor_double(player.y - 0.2D), z);

        if (mc.theWorld.isAirBlock(below)) {
            return true;
        }

        double dx = player.x - x;
        dx = Math.min(dx, 1.0D - dx);
        double dz = player.z - z;
        dz = Math.min(dz, 1.0D - dz);
        return Math.min(dx, dz) < 0.4D;
    }

    private void beginVelocity(TrackedPlayer player) {
        List<VelocitySample> attackers = findAttackers(player);

        if (attackers.isEmpty()) {
            player.data(VelocityData.class, VelocityData::new).analysis = null;
            return;
        }

        AxisAlignedBB box = new AxisAlignedBB(player.x - 0.300000011920929D, player.y,
                player.z - 0.300000011920929D, player.x + 0.300000011920929D,
                player.y + 1.799999952316284D, player.z + 0.300000011920929D);
        ArrayList<Float> directions = new ArrayList<>();
        double step = (box.maxX - box.minX) / 5.0D;

        for (VelocitySample attacker : attackers) {
            for (double x = box.minX; x < box.maxX; x += step) {
                for (double z = box.minZ; z < box.maxZ; z += step) {
                    directions.add(yawBetween(new Vec3(x, attacker.entity.posY, z), attacker.position));
                }
            }
        }

        VelocityAnalysis analysis = new VelocityAnalysis(directions);
        mergeDamage(player, analysis);
        player.data(VelocityData.class, VelocityData::new).analysis = analysis;
    }

    private void mergeDamage(TrackedPlayer player, VelocityAnalysis analysis) {
        VelocityData data = player.data(VelocityData.class, VelocityData::new);
        List<Float> previous = new ArrayList<>(analysis.directions);
        data.damage.removeIf(damage -> damage.timer.hasElapsed(DAMAGE_WINDOW));

        for (VelocityDamage damage : data.damage) {
            analysis.directions.add(damage.direction);
        }

        for (float direction : previous) {
            data.damage.add(new VelocityDamage(direction));
        }
    }

    private List<VelocitySample> findAttackers(TrackedPlayer target) {
        List<VelocitySample> samples = new ArrayList<>();
        double height = target.entity.getEyeHeight();
        Vec3 upper = new Vec3(target.x, target.y + height, target.z);
        Vec3 middle = new Vec3(target.x, target.y + height / 2.0D, target.z);
        Vec3 bottom = new Vec3(target.x, target.y, target.z);

        if (consumeAttack(target.entity)) {
            samples.add(new VelocitySample(target.entity, new Vec3(target.x, target.y + height, target.z)));
        }

        for (TrackedPlayer player : PLAYERS.values()) {
            EntityPlayer attacker = player.entity;

            if (attacker == target.entity) {
                continue;
            }

            Vec3 position = new Vec3(player.x, player.y + attacker.getEyeHeight(), player.z);

            if (target.entity.getDistanceSq(position.xCoord, position.yCoord, position.zCoord) > ATTACK_RANGE
                    || player.swingTimer.hasElapsed(SWING_WINDOW)) {
                continue;
            }

            float tolerance = player.rotationDelta > 50.0F ? 88.0F : 64.0F;
            boolean aimed = false;

            for (Vec3 point : new Vec3[]{upper, middle, bottom}) {
                float yaw = yawBetween(point, position);
                float pitch = pitchBetween(point, position);
                float deltaYaw = MathHelper.wrapAngleTo180_float(player.yaw - yaw);
                float deltaPitch = player.pitch - pitch;

                if (Math.sqrt(deltaYaw * deltaYaw + deltaPitch * deltaPitch) < tolerance) {
                    aimed = true;
                    break;
                }
            }

            if (aimed) {
                samples.add(new VelocitySample(attacker, position));
            }
        }

        return samples;
    }

    private static float yawBetween(Vec3 target, Vec3 origin) {
        double x = target.xCoord - origin.xCoord;
        double z = target.zCoord - origin.zCoord;
        return (float) (Math.atan2(z, x) * 180.0D / Math.PI - 90.0D);
    }

    private static float pitchBetween(Vec3 target, Vec3 origin) {
        double x = target.xCoord - origin.xCoord;
        double y = target.yCoord - origin.yCoord;
        double z = target.zCoord - origin.zCoord;
        return (float) -(Math.atan2(y, Math.sqrt(x * x + z * z)) * 180.0D / Math.PI);
    }

    private boolean consumeAttack(EntityPlayer target) {
        long now = System.currentTimeMillis();

        for (int i = 0; i < pending.size(); i++) {
            PendingVelocity attack = pending.get(i);
            long age = now - attack.timer.getLast();

            if (age > PENDING_WINDOW + 200L) {
                pending.remove(i--);
                continue;
            }

            if (attack.player == target) {
                pending.clear();
                return true;
            }
        }

        return false;
    }

    private void processVelocity(TrackedPlayer player) {
        VelocityData data = player.peek(VelocityData.class);

        if (data == null || data.analysis == null) {
            return;
        }

        VelocityAnalysis analysis = data.analysis;
        Vec3 position = new Vec3(player.x, player.y, player.z);

        if (analysis.lastPosition != null && position.squareDistanceTo(analysis.lastPosition) <= 0.001D) {
            return;
        }

        analysis.lastPosition = position;

        if (!player.recentIntervals.isEmpty()) {
            double sum = 0.0D;

            for (long value : player.recentIntervals) {
                sum += value;
            }

            double average = sum / player.recentIntervals.size();

            if (average > analysis.maximumInterval) {
                analysis.maximumInterval = average;
            }
        }

        if (!analysis.launched) {
            if (analysis.waitingTicks >= 5) {
                data.analysis = null;
                return;
            }

            if ((player.collidingBelow || analysis.waitingTicks >= 1) && player.motionY > 0.21D
                    && player.motionY > player.previousMotionY) {
                if (analysis.uncertainLaunch) {
                    double angle = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));

                    if (angle < 0.0D) {
                        angle += 360.0D;
                    }

                    analysis.directions.add((float) angle);
                }

                analysis.responseTicks = 0;
                analysis.launched = true;
                analysis.uncertainLaunch = !player.previouslyCollidingBelow || !player.collidingBelow;
                player.damageTimer.reset();
            }

            analysis.waitingTicks++;
        }

        if (!analysis.launched) {
            return;
        }

        analysis.movement += player.horizontalSpeed;
        int ticks = analysis.responseTicks;
        boolean exempt = velocityObstructed(player, analysis);

        if (!exempt && analysis.movement == 0.0D) {
            finishVelocity(player, analysis);
            return;
        }

        if (!exempt && (ticks != 0 || !matchDirection(analysis, player, 75.5D))
                && (ticks < 1 || !conflictingDirection(analysis, player, 75.5D))) {
            int required = analysis.movement < 1.0D ? 4 : 3;

            if (!analysis.uncertainLaunch) {
                required = 3;
            }

            if (ticks < required && !player.collidingBelow) {
                analysis.responseTicks = ticks + 1;
                return;
            }

            finishVelocity(player, analysis);
            return;
        }

        data.analysis = null;
    }

    private boolean velocityObstructed(TrackedPlayer player, VelocityAnalysis analysis) {
        AxisAlignedBB box = new AxisAlignedBB(player.x - 0.300000011920929D, player.y,
                player.z - 0.300000011920929D, player.x + 0.300000011920929D,
                player.y + 1.799999952316284D, player.z + 0.300000011920929D).expand(0.3D, 0.0D, 0.3D);

        if (Collisions.any(mc.theWorld, mc.thePlayer, box)) {
            return true;
        }

        if (Math.abs(player.horizontalSpeed) > 1.7D || Math.abs(player.motionY) > 1.0D) {
            return true;
        }

        return player.collidingBelow && analysis.responseTicks < 2;
    }

    private boolean matchDirection(VelocityAnalysis analysis, TrackedPlayer player, double tolerance) {
        double angle = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));

        if (angle < 0.0D) {
            angle += 360.0D;
        }

        float minimum = Float.MAX_VALUE;

        for (float direction : analysis.directions) {
            float distance = Math.abs(MathHelper.wrapAngleTo180_float((float) (direction - angle)));

            if (minimum > distance) {
                minimum = distance;
                analysis.closestDirection = direction;
            }
        }

        analysis.initialDirection = (float) angle;
        analysis.directionSpread = minimum;
        return minimum <= tolerance;
    }

    private boolean conflictingDirection(VelocityAnalysis analysis, TrackedPlayer player, double tolerance) {
        double direction = Math.toDegrees(Math.atan2(-player.motionX, player.motionZ));

        if (direction < 0.0D) {
            direction += 360.0D;
        }

        float distance = Math.abs(MathHelper.wrapAngleTo180_float((float) (analysis.initialDirection - direction)));

        if (distance > (analysis.directionSpread < 75.0D ? 26.0F : 40.0F)) {
            return true;
        }

        for (float angle : analysis.directions) {
            if (tolerance > Math.abs(MathHelper.wrapAngleTo180_float((float) (angle - direction)))) {
                return true;
            }
        }

        return false;
    }

    private void finishVelocity(TrackedPlayer player, VelocityAnalysis analysis) {
        player.data(VelocityData.class, VelocityData::new).analysis = null;

        if (analysis.movement != 0.0D) {
            int required = analysis.movement < 1.0D ? 4 : 3;

            if (!analysis.uncertainLaunch) {
                required = 3;
            }

            if (required > analysis.responseTicks) {
                player.decay(Check.VELOCITY, 0.97399998F);
                return;
            }
        }

        flag(player, Check.VELOCITY, 1.0F);
    }

    private static final class FrictionState {
        private static final Map<EntityPlayer, FrictionState> STATES = new HashMap<>();

        private Sample sample;
        private float direction;
        private float previousYaw;

        private static FrictionState of(TrackedPlayer player) {
            FrictionState state = STATES.computeIfAbsent(player.entity, key -> new FrictionState());
            state.previousYaw = player.yaw;
            return state;
        }

        private static void clear() {
            STATES.clear();
        }
    }

    private static final class Collisions {
        private Collisions() {
        }

        private static boolean below(WorldClient world, EntityPlayer self, AxisAlignedBB box, double maxY) {
            boolean outside = self.isOutsideBorder();
            self.setOutsideBorder(false);

            try {
                for (AxisAlignedBB collision : world.getCollidingBoundingBoxes(self, box)) {
                    if (collision.maxY <= maxY) {
                        return true;
                    }
                }
            } finally {
                self.setOutsideBorder(outside);
            }

            return false;
        }

        private static boolean any(WorldClient world, EntityPlayer self, AxisAlignedBB box) {
            boolean outside = self.isOutsideBorder();
            self.setOutsideBorder(false);

            try {
                return !world.getCollidingBoundingBoxes(self, box).isEmpty();
            } finally {
                self.setOutsideBorder(outside);
            }
        }
    }

    private void clear() {
        PLAYERS.clear();
        pending.clear();
        FrictionState.clear();
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        clear();
    }

    @Override
    public void onDisable() {
        clear();
    }

    private static final class Flag {
        private final String key;
        private final String name;
        private final Check check;

        private Flag(String name, Check check) {
            this.key = name.toLowerCase(Locale.ROOT);
            this.name = name;
            this.check = check;
        }
    }
}