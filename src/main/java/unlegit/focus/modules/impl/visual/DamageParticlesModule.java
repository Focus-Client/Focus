package unlegit.focus.modules.impl.visual;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.DataWatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import unlegit.focus.core.events.annotations.EventLink;
import unlegit.focus.core.events.impl.client.ServerPacketEvent;
import unlegit.focus.core.events.impl.player.update.PreUpdateEvent;
import unlegit.focus.core.events.impl.render.Render3DEvent;
import unlegit.focus.core.events.impl.world.WorldJoinEvent;
import unlegit.focus.core.settings.impl.BoolSetting;
import unlegit.focus.core.settings.impl.ColorSetting;
import unlegit.focus.core.settings.impl.ModeSetting;
import unlegit.focus.core.settings.impl.NumberSetting;
import unlegit.focus.modules.Module;
import unlegit.focus.modules.ModuleCategory;
import unlegit.focus.utilities.impl.client.ColorUtils;
import unlegit.focus.utilities.impl.math.MathUtils;

import java.awt.*;
import java.util.*;
import java.util.List;

public class DamageParticlesModule extends Module {

    private static final double MAX_DISTANCE_SQ = 576.0;
    private static final long PENDING_TIMEOUT = 100L;
    private static final long FADE_MS = 500L;
    private static final float SPREAD_XZ = 1.5F;
    private static final float SPREAD_Y = 0.4F;
    private static final float TEXT_SCALE = 0.03F;
    private static final int MIN_ALPHA = 25;
    private static final int HEALTH_DATA_ID = 6;

    public DamageParticlesModule() {
        super("Damage Particles", "Shows 3D floating text displaying health lost or gained.", ModuleCategory.VISUAL);
    }

    public static final ModeSetting<Display> display = mode("Display", Display.DAMAGE_ONLY);
    public static final NumberSetting timeout = number("Timeout", 3.5, 1.0, 6.0, 0.5);
    public static final BoolSetting useClientColor = bool("Use Client Color", true);
    public static final ColorSetting color = color("Color", 0xDC9090FF, () -> !useClientColor.getValue());

    public enum Display {
        DAMAGE_ONLY("Damage Only"),
        ALWAYS("Always");

        private final String name;

        Display(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Map<Integer, Pending> pending = new HashMap<>();
    private final Random random = new Random();

    @EventLink
    public void onUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        synchronized (particles) {
            particles.removeIf(this::isExpired);
        }

        long now = System.currentTimeMillis();

        synchronized (pending) {
            pending.values().removeIf(data -> now - data.time > PENDING_TIMEOUT);
        }
    }

    @EventLink
    public void onRender3D(Render3DEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        synchronized (particles) {
            if (particles.isEmpty()) {
                return;
            }

            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);

            for (Particle particle : particles) {
                renderParticle(particle, mc.getRenderManager());
            }

            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.disableBlend();
        }
    }

    @EventLink
    public void onServerPacket(ServerPacketEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }

        Packet<?> packet = event.getPacket();

        if (packet instanceof S19PacketEntityStatus) {
            S19PacketEntityStatus status = (S19PacketEntityStatus) packet;

            if (status.getOpCode() != 2 || display.getValue() == Display.ALWAYS) {
                return;
            }

            Entity view = mc.getRenderViewEntity();
            Entity entity = status.getEntity(mc.theWorld);

            if (view == null || !(entity instanceof EntityPlayer) || entity == mc.thePlayer
                    || entity.getDistanceSqToEntity(view) > MAX_DISTANCE_SQ) {
                return;
            }

            synchronized (pending) {
                pending.put(entity.getEntityId(), new Pending((EntityPlayer) entity));
            }

            return;
        }

        if (!(packet instanceof S1CPacketEntityMetadata)) {
            return;
        }

        S1CPacketEntityMetadata metadata = (S1CPacketEntityMetadata) packet;
        int entityId = metadata.getEntityId();
        boolean always = display.getValue() == Display.ALWAYS;
        Pending data;

        synchronized (pending) {
            data = pending.get(entityId);
        }

        if (data == null && !always) {
            return;
        }

        List<DataWatcher.WatchableObject> values = metadata.func_149376_c();

        if (values == null) {
            return;
        }

        for (DataWatcher.WatchableObject value : values) {
            if (value.getObjectType() != 3 || value.getDataValueId() != HEALTH_DATA_ID) {
                continue;
            }

            EntityPlayer player;

            if (always) {
                Entity entity = mc.theWorld.getEntityByID(entityId);

                if (!(entity instanceof EntityPlayer)) {
                    return;
                }

                player = (EntityPlayer) entity;
            } else {
                player = data.entity;
            }

            addParticle(player, always, player.getHealth(), (Float) value.getObject());
            return;
        }
    }

    @EventLink
    public void onWorldJoin(WorldJoinEvent event) {
        clear();
    }

    @Override
    public void onDisable() {
        clear();
    }

    private boolean isExpired(Particle particle) {
        if (System.currentTimeMillis() - particle.time > timeout.getValue().floatValue() * 1000.0F + 470) {
            return true;
        }

        Entity camera = mc.getRenderViewEntity();

        if (camera == null) {
            return true;
        }

        double x = camera.posX - particle.position.xCoord;
        double y = camera.posY - particle.position.yCoord;
        double z = camera.posZ - particle.position.zCoord;
        return x * x + y * y + z * z >= MAX_DISTANCE_SQ;
    }

    private void renderParticle(Particle particle, RenderManager manager) {
        int alpha = particle.color >>> 24;
        long elapsed = System.currentTimeMillis() - particle.time;
        int duration = (int) (timeout.getValue().floatValue() * 1000.0F);

        if (elapsed >= duration) {
            long remaining = duration + FADE_MS - elapsed;

            if (remaining < 30) {
                return;
            }

            alpha = (int) ((float) remaining / FADE_MS * alpha);
        }

        if (alpha < MIN_ALPHA) {
            return;
        }

        GL11.glPushMatrix();
        GL11.glTranslated(particle.position.xCoord - manager.viewerPosX,
                particle.position.yCoord - manager.viewerPosY,
                particle.position.zCoord - manager.viewerPosZ);
        GL11.glRotatef(-manager.playerViewY, 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(manager.playerViewX, 1.0F, 0.0F, 0.0F);
        GL11.glScalef(-TEXT_SCALE, -TEXT_SCALE, -TEXT_SCALE);
        mc.fontRendererObj.drawString(particle.text, particle.textX, 0.0F,
                (alpha << 24) | (particle.color & 0xFFFFFF), true);
        GL11.glPopMatrix();
    }

    private void addParticle(EntityLivingBase entity, boolean signed, float oldHealth, float newHealth) {
        String text;
        float fraction;

        if (signed) {
            float delta = (float) MathUtils.round(newHealth - oldHealth, 1);

            if (delta > 0.0F) {
                text = "+" + delta;
                fraction = 0.0F;
            } else if (delta < 0.0F) {
                text = Float.toString(delta);
                fraction = Math.min(-delta / 6.0F, 1.0F);
            } else {
                return;
            }
        } else {
            if (oldHealth <= newHealth) {
                return;
            }

            float delta = (float) MathUtils.round(oldHealth - newHealth, 1);
            text = Float.toString(delta);
            fraction = Math.min(delta / 6.0F, 1.0F);
        }

        Color selected = useClientColor.getValue() ? ColorUtils.getColor() : color.getColor();
        Color dark = new Color((int) (selected.getRed() * 0.63F), (int) (selected.getGreen() * 0.63F),
                (int) (selected.getBlue() * 0.63F), selected.getAlpha());
        int argb = ColorUtils.interpolateColor(dark, selected.brighter(), fraction);

        double x = (random.nextDouble() - 0.5) * SPREAD_XZ;
        double y = (random.nextDouble() - 0.5) * SPREAD_Y;
        double z = (random.nextDouble() - 0.5) * SPREAD_XZ;
        Vec3 position = new Vec3(entity.posX + x, entity.posY + entity.getEyeHeight() - 0.2 + y, entity.posZ + z);

        synchronized (particles) {
            particles.add(new Particle(text, argb, position));
        }

        synchronized (pending) {
            pending.remove(entity.getEntityId());
        }
    }

    private void clear() {
        synchronized (particles) {
            particles.clear();
        }

        synchronized (pending) {
            pending.clear();
        }
    }

    private static final class Particle {
        private final String text;
        private final float textX;
        private final Vec3 position;
        private final long time;
        private final int color;

        private Particle(String text, int color, Vec3 position) {
            this.text = text;
            this.textX = -mc.fontRendererObj.getStringWidth(text) * 0.5F;
            this.position = position;
            this.time = System.currentTimeMillis();
            this.color = color;
        }
    }

    private static final class Pending {
        private final EntityPlayer entity;
        private final long time;

        private Pending(EntityPlayer entity) {
            this.entity = entity;
            this.time = System.currentTimeMillis();
        }
    }
}
