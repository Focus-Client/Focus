package unlegit.focus.modules.impl.ghost;

import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.RotationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.annotations.EventPriority;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.core.settings.impl.SectionSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.modules.impl.player.ScaffoldModule;
import unlegit.focus.utilities.impl.client.PacketUtils;
import unlegit.focus.utilities.impl.math.RayCastUtils;
import unlegit.focus.utilities.impl.player.BlockUtils;
import unlegit.focus.utilities.impl.player.ScaffoldUtils;
import unlegit.focus.utilities.impl.player.SlotUtils;

public class ClutchModule extends Module {

    private static final int VOID_SCAN = 10;

    public ClutchModule() {
        super("Clutch", "Places blocks under you when you fall into the void.", ModuleCategory.GHOST);
    }

    public static final ModeSetting<Mode> mode = mode("Mode", Mode.SNEAK);
    public static final NumberSetting distance = number("Distance", 5, 1, 10, 1, () -> mode.getValue() == Mode.VOID);

    public static final SectionSetting rotationsSection = section("Rotations");
    public static final NumberSetting minRotationSpeed = rotationsSection.number("Min Rotation Speed", 4, 0, 10, 0.5f);
    public static final NumberSetting maxRotationSpeed = rotationsSection.number("Max Rotation Speed", 8, 0, 10, 0.5f);

    public static final SectionSetting placementSection = section("Placement");
    public static final NumberSetting minPlaceDelay = placementSection.number("Min Place Delay", 0, 0, 5, 1);
    public static final NumberSetting maxPlaceDelay = placementSection.number("Max Place Delay", 1, 0, 5, 1);

    public enum Mode {
        SNEAK("Sneak"),
        VOID("Void");

        public final String name;

        Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return name;
        }
    }

    private final float[] rotations = new float[]{0.0f, 0.0f};
    private Vec3 safePos;
    private int placeTicks;
    private double placeDelay;
    private boolean swapped;
    private ScaffoldModule scaffoldModule;

    @EventLink(value = EventPriority.HIGH)
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) {
            return;
        }

        if (getSuffix() != mode.getValue().toString()) {
            setSuffix(mode.getValue().toString());
        }

        boolean scaffolding = isScaffoldEnabled();
        setCancelled(scaffolding);

        if (mc.thePlayer.ticksExisted <= 50 || scaffolding || !canTrigger()) {
            restore();
            reset();
            return;
        }

        int blockSlot = ScaffoldUtils.getBlockSlot();
        if (blockSlot == -1) {
            restore();
            return;
        }

        ItemStack stack = mc.thePlayer.inventory.getStackInSlot(blockSlot);
        if (stack == null || !(stack.getItem() instanceof ItemBlock)) {
            restore();
            return;
        }

        if (mc.thePlayer.inventory.currentItem != blockSlot) {
            SlotUtils.swap(blockSlot, true);
            swapped = true;
        }

        ScaffoldUtils.BlockInfo info = ScaffoldUtils.getBlockInfo(false, 0);
        if (info == null) {
            return;
        }

        aim(info);
        place(info, stack);
    }

    private boolean canTrigger() {
        if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava() || mc.thePlayer.isOnLadder()) {
            return false;
        }

        if (mode.getValue() == Mode.SNEAK && !mc.gameSettings.keyBindSneak.isKeyDown()) {
            return false;
        }

        if (mc.thePlayer.onGround) {
            safePos = new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
            return false;
        }

        if (mc.thePlayer.offGroundTicks <= 2) {
            return false;
        }

        return overVoid() || mode.getValue() == Mode.SNEAK;
    }

    private boolean overVoid() {
        int scan = mode.getValue() == Mode.VOID ? distance.getValue().intValue() : VOID_SCAN;
        int x = (int) Math.floor(mc.thePlayer.posX);
        int z = (int) Math.floor(mc.thePlayer.posZ);
        int startY = (int) Math.floor(mc.thePlayer.posY);

        for (int y = startY; y > startY - scan; y--) {
            if (!BlockUtils.isReplaceable(new BlockPos(x, y, z))) {
                return false;
            }
        }

        return true;
    }

    private void aim(ScaffoldUtils.BlockInfo info) {
        rotations[0] = mc.thePlayer.rotationYaw;
        rotations[1] = mc.thePlayer.rotationPitch;

        ScaffoldUtils.getRotationsToBlock(info.blockPos(), info.facing(), rotations);

        RotationComponent.setRotations(rotations, random(minRotationSpeed.getValue(), maxRotationSpeed.getValue()), RotationComponent.MoveFix.SILENT);
    }

    private void place(ScaffoldUtils.BlockInfo info, ItemStack stack) {
        if (placeTicks < placeDelay) {
            placeTicks++;
            return;
        }

        BlockPos pos = info.blockPos();
        EnumFacing facing = info.facing();

        if (!RayCastUtils.overBlock(facing, pos, true)) {
            return;
        }

        Vec3 hitVec = ScaffoldUtils.computeHitVec(pos, facing);

        if (mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, stack, pos, facing, hitVec)) {
            PacketUtils.sendPacket(new C0APacketAnimation());
        }

        placeTicks = 0;
        placeDelay = random(minPlaceDelay.getValue(), maxPlaceDelay.getValue());
    }

    private boolean isScaffoldEnabled() {
        if (scaffoldModule == null) {
            scaffoldModule = Focus.INSTANCE.getModuleManager().getModule(ScaffoldModule.class);
        }

        return scaffoldModule != null && scaffoldModule.isEnabled();
    }

    private static double random(double min, double max) {
        if (max <= min) {
            return min;
        }

        return min + Math.random() * (max - min);
    }

    private void restore() {
        if (!swapped) {
            return;
        }

        SlotUtils.swapBack();
        swapped = false;
    }

    private void reset() {
        placeTicks = 0;
    }

    @Override
    public void onEnable() {
        safePos = null;
        placeTicks = 0;
        swapped = false;
        placeDelay = random(minPlaceDelay.getValue(), maxPlaceDelay.getValue());

        if (mc.thePlayer != null) {
            rotations[0] = mc.thePlayer.rotationYaw;
            rotations[1] = mc.thePlayer.rotationPitch;
        }
    }

    @Override
    public void onDisable() {
        safePos = null;
        placeTicks = 0;
        restore();
    }
}
