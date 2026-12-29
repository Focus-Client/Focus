package unlegit.focus.modules.impl.player.beddefense;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import unlegit.focus.Focus;
import unlegit.focus.components.impl.NotificationComponent;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ClientPacketEvent;
import unlegit.focus.core.events.impl.client.KeyPressEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.rendering.lwjgl.Keyboard;
import unlegit.focus.core.settings.impl.BedDefenseSetting;
import unlegit.focus.utilities.Utility;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BedDefenseRecorder extends Utility {

    public enum Stage {
        IDLE, WAITING_FOR_BED, RECORDING
    }

    private static final String TITLE = "Bed Defense";

    private final BedDefenseSetting setting;
    private final List<BedDefensePlacement> placements = new ArrayList<>();
    private final Set<BlockPos> recordedPositions = new HashSet<>();
    private Stage stage = Stage.IDLE;
    private String name;
    private BedAnchor anchor;
    private boolean listening;

    public BedDefenseRecorder(BedDefenseSetting setting) {
        this.setting = setting;
    }

    public boolean isRecording() {
        return stage != Stage.IDLE;
    }

    public void begin(String presetName) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            NotificationComponent.pop(TITLE, "Join a world before recording a defense.");
            return;
        }
        clear();
        this.name = presetName;
        anchor = BedAnchor.findNearbyBed(mc.thePlayer.getPositionVector());
        subscribe();
        if (anchor == null) {
            stage = Stage.WAITING_FOR_BED;
            NotificationComponent.pop(TITLE, "Place down a bed to start recording your defense.");
        } else {
            startRecording();
        }
    }

    private void startRecording() {
        stage = Stage.RECORDING;
        NotificationComponent.pop(TITLE, "Start placing your defense, then press Ctrl+R to save it.");
    }

    private void subscribe() {
        if (!listening) {
            Focus.INSTANCE.getEventBus().subscribe(this);
            listening = true;
        }
    }

    private void unsubscribe() {
        if (listening) {
            Focus.INSTANCE.getEventBus().unsubscribe(this);
            listening = false;
        }
    }

    @EventLink
    public void onUpdate(PreUpdateEvent event) {
        if (stage == Stage.IDLE || mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        if (stage == Stage.WAITING_FOR_BED) {
            anchor = BedAnchor.findNearbyBed(mc.thePlayer.getPositionVector());
            if (anchor != null) {
                startRecording();
            }
            return;
        }
        BlockPos first = anchor.origin;
        BlockPos second = first.add(anchor.forwardX, 0, anchor.forwardZ);
        if (mc.theWorld.getBlockState(first).getBlock() == Blocks.bed
                && mc.theWorld.getBlockState(second).getBlock() == Blocks.bed
                && Math.min(first.distanceSqToCenter(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ),
                second.distanceSqToCenter(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ)) <= 400.0D) {
            return;
        }
        NotificationComponent.pop(TITLE, "Recording interrupted.");
        reset();
    }

    @EventLink
    public void onPacket(ClientPacketEvent event) {
        if (stage != Stage.RECORDING) {
            return;
        }
        if (!(event.getPacket() instanceof C08PacketPlayerBlockPlacement packet)) {
            return;
        }
        BlockPos clicked = packet.getPosition();
        int direction = packet.getPlacedBlockDirection();
        if (clicked == null || direction < 0 || direction > 5) {
            return;
        }
        ItemStack stack = packet.getStack();
        if (stack == null || !(stack.getItem() instanceof ItemBlock itemBlock)) {
            return;
        }
        EnumFacing side = EnumFacing.getFront(direction);
        BlockPos pos = mc.theWorld.getBlockState(clicked).getBlock().isReplaceable(mc.theWorld, clicked)
                ? clicked : clicked.offset(side);
        Block block = itemBlock.getBlock();
        if (block == Blocks.bed || anchor.isBedPosition(pos) || recordedPositions.contains(pos)) {
            return;
        }
        if (placements.size() >= 256) {
            NotificationComponent.pop(TITLE, "This defense has reached the placement limit.");
            return;
        }
        try {
            placements.add(anchor.toPlacement(pos, block));
            recordedPositions.add(pos);
        } catch (IllegalArgumentException exception) {
            NotificationComponent.pop(TITLE, "That block is too far from the bed to record.");
        }
    }

    @EventLink
    public void onKey(KeyPressEvent event) {
        if (stage == Stage.IDLE || event.getKey() != Keyboard.KEY_R || !Keyboard.isKeyDown(Keyboard.KEY_LCONTROL)) {
            return;
        }
        if (stage == Stage.WAITING_FOR_BED) {
            NotificationComponent.pop(TITLE, "Place down a bed before saving the preset.");
            return;
        }
        if (placements.isEmpty()) {
            NotificationComponent.pop(TITLE, "Place at least one defense block before saving.");
            return;
        }
        int count = placements.size();
        if (setting.addRecordedPreset(name, placements)) {
            NotificationComponent.pop(TITLE, "Saved " + name + " with " + count + " placements.");
        } else {
            NotificationComponent.pop(TITLE, "Could not save the preset in this configuration.");
        }
        reset();
    }

    public void reset() {
        clear();
        unsubscribe();
    }

    private void clear() {
        stage = Stage.IDLE;
        name = null;
        anchor = null;
        placements.clear();
        recordedPositions.clear();
    }
}
