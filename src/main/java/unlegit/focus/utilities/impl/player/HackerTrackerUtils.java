package unlegit.focus.utilities.impl.player;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import unlegit.focus.modules.impl.visual.HackerDetectorModule;

import java.util.*;
import java.util.function.Supplier;

public final class HackerTrackerUtils {

    private HackerTrackerUtils() {
    }

    public static final class Timer {
        private long last;

        public Timer() {
            this(System.currentTimeMillis());
        }

        public Timer(long last) {
            this.last = last;
        }

        public void reset() {
            last = System.currentTimeMillis();
        }

        public boolean hasElapsed(long millis) {
            return last + millis <= System.currentTimeMillis();
        }

        public long getLast() {
            return last;
        }

        public long elapsed() {
            return System.currentTimeMillis() - last;
        }
    }

    public static class CheckData {
    }

    public static final class Sample {
        public final float direction;
        public final double speed;
        public final float yaw;
        public int ticks;

        public Sample(float direction, double speed, float yaw) {
            this.direction = direction;
            this.speed = speed;
            this.yaw = yaw;
        }
    }

    public static final class VelocitySample {
        public final EntityPlayer entity;
        public final Vec3 position;

        public VelocitySample(EntityPlayer entity, Vec3 position) {
            this.entity = entity;
            this.position = position;
        }
    }

    public static final class VelocityDamage {
        public final Timer timer = new Timer();
        public final float direction;

        public VelocityDamage(float direction) {
            this.direction = direction;
        }
    }

    public static final class VelocityAnalysis {
        public final ArrayList<Float> directions;
        public Vec3 lastPosition;
        public float initialDirection;
        public double directionSpread;
        public double closestDirection;
        public double movement;
        public double maximumInterval;
        public int responseTicks;
        public int waitingTicks;
        public boolean launched;
        public boolean uncertainLaunch;

        public VelocityAnalysis(ArrayList<Float> directions) {
            this.directions = directions;
        }
    }

    public static final class VelocityData extends CheckData {
        public VelocityAnalysis analysis;
        public final List<VelocityDamage> damage = new ArrayList<>();
    }

    public static final class PendingVelocity {
        public final EntityPlayer player;
        public final Timer timer = new Timer();

        public PendingVelocity(EntityPlayer player) {
            this.player = player;
        }
    }

    public static final class ScaffoldData extends CheckData {
        public ItemStack heldStack;
        public final Timer rotationTimer = new Timer();
        public final Timer lastRotationTimer = new Timer();
        public final Timer swapTimer = new Timer();
        public float lastRotationDelta;
        public float buffer;
        public boolean initializedEquipment;
    }

    public static final class ScaffoldPlacementData extends CheckData {
        public float buffer;
        public final ArrayDeque<BlockPos> positions = new ArrayDeque<>();
        public final Timer placementTimer = new Timer(0L);
        public Boolean sneaking;
        public final Timer sneakTimer = new Timer(0L);
    }

    public static final class FastUseData extends CheckData {
        public final ArrayList<Timer> pending = new ArrayList<>();
        public float buffer;
    }

    public static final class AutoBlockData extends CheckData {
        public float buffer;
    }

    public static final class SprintData extends CheckData {
        public float buffer;
        public int sprintTicks;
    }

    public static final class TimingData extends CheckData {
        public final Timer timer = new Timer(0L);
        public int pending;
    }

    public static final class TrackedPlayer {
        public final EntityPlayer entity;
        public final Map<Class<?>, CheckData> checkData = new HashMap<>();
        public final ArrayDeque<Long> intervals = new ArrayDeque<>();
        public final ArrayDeque<Long> recentIntervals = new ArrayDeque<>();
        public final Map<HackerDetectorModule.Check, Float> violations = new HashMap<>();
        public final Timer movementTimer = new Timer();
        public final Timer damageTimer = new Timer();
        public final Timer swingTimer = new Timer();
        public long useStartedAt = -1L;
        public int itemUseTicks;
        public int useTicks;
        public float yaw;
        public float pitch;
        public double x;
        public double y;
        public double z;
        public double motionX;
        public double motionY;
        public double motionZ;
        public double horizontalSpeed;
        public double previousMotionY;
        public double previousHorizontalSpeed;
        public float deltaYaw;
        public float deltaPitch;
        public float rotationDelta;
        public boolean onGround;
        public boolean previousOnGround;
        public boolean collidingBelow;
        public boolean previouslyCollidingBelow;
        public boolean sneaking;
        public boolean sprinting;
        public boolean usingItem;
        public boolean flagged;
        public String name;

        public TrackedPlayer(EntityPlayer entity) {
            this.entity = entity;
            name = entity.getGameProfile().getName();
            x = entity.posX;
            y = entity.posY;
            z = entity.posZ;
            motionX = entity.motionX;
            motionY = entity.motionY;
            motionZ = entity.motionZ;
            horizontalSpeed = Math.hypot(motionX, motionZ);
            previousMotionY = motionY;
            previousHorizontalSpeed = horizontalSpeed;
            yaw = entity.rotationYaw;
            pitch = entity.rotationPitch;
            onGround = entity.onGround;
            previousOnGround = entity.onGround;
            sneaking = entity.isSneaking();
            sprinting = entity.isSprinting();
        }

        @SuppressWarnings("unchecked")
        public <T extends CheckData> T data(Class<T> type, Supplier<T> factory) {
            return (T) checkData.computeIfAbsent(type, key -> factory.get());
        }

        public <T extends CheckData> T peek(Class<T> type) {
            return type.cast(checkData.get(type));
        }

        public float decay(HackerDetectorModule.Check check, float multiplier) {
            Float current = violations.get(check);

            if (current == null) {
                return 0.0F;
            }

            float value = Math.max(0.0F, current * multiplier);

            if (!flagged) {
                violations.put(check, value);
            }

            return value;
        }

        public void pushInterval(long millis) {
            if (intervals.size() >= 40) {
                intervals.pollFirst();
            }

            if (recentIntervals.size() >= 2) {
                recentIntervals.pollFirst();
            }

            intervals.addLast(millis);
            recentIntervals.addLast(millis);
        }

        public void recordMovementTime() {
            if (!movementTimer.hasElapsed(3000L)) {
                pushInterval(movementTimer.elapsed());
            }

            movementTimer.reset();
        }

        public void updateRotation(float newYaw, float newPitch, boolean rotated) {
            deltaYaw = newYaw - yaw;
            yaw = newYaw;

            if (rotated) {
                deltaPitch = newPitch - pitch;
                pitch = newPitch;
            }

            float wrapped = net.minecraft.util.MathHelper.wrapAngleTo180_float(deltaYaw);
            rotationDelta = (float) Math.sqrt(wrapped * wrapped + deltaPitch * deltaPitch);
        }

        public void updatePosition(double newX, double newY, double newZ) {
            previousMotionY = motionY;
            previousHorizontalSpeed = horizontalSpeed;
            motionX = newX - x;
            motionY = newY - y;
            motionZ = newZ - z;
            x = newX;
            y = newY;
            z = newZ;
            horizontalSpeed = Math.hypot(motionX, motionZ);
        }

        public void onMetadata(List<net.minecraft.entity.DataWatcher.WatchableObject> objects) {
            for (net.minecraft.entity.DataWatcher.WatchableObject watched : objects) {
                if (watched.getDataValueId() != 0 || !(watched.getObject() instanceof Byte)) {
                    continue;
                }

                byte flags = (Byte) watched.getObject();
                boolean sneak = (flags & 2) != 0;
                boolean sprint = (flags & 8) != 0;

                if ((flags & 16) != 0) {
                    if (!usingItem) {
                        useStartedAt = System.currentTimeMillis();
                        usingItem = true;
                    }

                    if (sneaking == sneak && sprinting == sprint) {
                        itemUseTicks++;
                    }
                } else {
                    useStartedAt = -1L;
                    usingItem = false;
                    itemUseTicks = 0;
                }

                sneaking = sneak;
                sprinting = sprint;
            }
        }
    }
}
