package unlegit.focus.modules.impl.visual;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.Vec3;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ColorSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.components.impl.BlinkComponent;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.render.Render3DUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class TrailsModule extends Module {

    private static final double LIFT = 0.00625;
    private static final double RESET_DISTANCE_SQ = 9.0;

    public TrailsModule() {
        super("Trails", "Draws a fading line behind you.", ModuleCategory.VISUAL);
    }

    public static final BoolSetting blinkOnly = bool("Blink Only", false);
    public static final NumberSetting moves = number("Moves", 10, 3, 60, 1);
    public static final NumberSetting width = number("Width", 2.0, 1.0, 5.0, 0.5);
    public static final BoolSetting useClientColor = bool("Use Client Color", true);
    public static final ColorSetting color = color("Color", 0xDC9090FF, () -> !useClientColor.getValue());

    private final ArrayDeque<Vec3> trail = new ArrayDeque<>();

    @EventLink
    public void onUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null) {
            return;
        }

        if (blinkOnly.getValue() && !BlinkComponent.isEnabled()) {
            trail.clear();
            return;
        }

        add(new Vec3(mc.thePlayer.lastTickPosX, mc.thePlayer.lastTickPosY + LIFT, mc.thePlayer.lastTickPosZ));
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (mc.thePlayer == null || trail.isEmpty()) {
            return;
        }

        float partialTicks = mc.timer.renderPartialTicks;
        List<Vec3> points = new ArrayList<>(trail);
        Vec3 last = points.get(points.size() - 1);

        points.add(new Vec3(
                mc.thePlayer.lastTickPosX + (mc.thePlayer.posX - mc.thePlayer.lastTickPosX) * partialTicks,
                last.yCoord + (mc.thePlayer.posY + LIFT - last.yCoord) * partialTicks,
                mc.thePlayer.lastTickPosZ + (mc.thePlayer.posZ - mc.thePlayer.lastTickPosZ) * partialTicks));

        GlStateManager.disableDepth();
        Render3DUtils.drawTrail(points, mc.getRenderManager(), useClientColor.getValue() ? ColorUtils.getColor() : color.getColor(), width.getValue().floatValue());
        GlStateManager.enableDepth();
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        Packet<?> packet = event.getPacket();

        if (packet instanceof S08PacketPlayerPosLook) {
            S08PacketPlayerPosLook position = (S08PacketPlayerPosLook) packet;

            if (mc.thePlayer == null
                    || mc.thePlayer.getDistanceSq(position.getX(), position.getY(), position.getZ()) > RESET_DISTANCE_SQ) {
                trail.clear();
            }

            return;
        }

        if (packet instanceof S01PacketJoinGame || packet instanceof S07PacketRespawn) {
            trail.clear();
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        trail.clear();
    }

    @Override
    public void onEnable() {
        trail.clear();
    }

    @Override
    public void onDisable() {
        trail.clear();
    }

    private void add(Vec3 point) {
        trail.addLast(point);

        int limit = moves.getValue().intValue();

        while (trail.size() > limit) {
            trail.removeFirst();
        }
    }
}
