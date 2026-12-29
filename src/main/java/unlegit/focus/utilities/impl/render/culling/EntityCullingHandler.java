package unlegit.focus.utilities.impl.render.culling;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.optifine.shaders.Shaders;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

public class EntityCullingHandler {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final ConcurrentHashMap<UUID, EntityOcclusionQuery> QUERIES = new ConcurrentHashMap<>();
    private static final boolean OPENGL33 = GL.getCapabilities().OpenGL33;
    private static final long QUERY_INTERVAL_MS = 50L;
    public static boolean enabled = false;
    private static int cleanupCounter;

    public static void renderOcclusionBox(AxisAlignedBB box) {
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.colorMask(false, false, false, false);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldRenderer = tessellator.getWorldRenderer();
        worldRenderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        worldRenderer.pos(box.minX, box.minY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.minZ).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.minZ).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.maxZ).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.maxZ).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.minZ).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.maxZ).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.maxZ).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.minZ).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.maxY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.maxY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.minZ).endVertex();
        worldRenderer.pos(box.maxX, box.minY, box.maxZ).endVertex();
        worldRenderer.pos(box.minX, box.minY, box.maxZ).endVertex();
        tessellator.draw();
        GlStateManager.depthMask(true);
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.enableAlpha();
    }

    public static boolean shouldCull(Entity entity) {
        if (!enabled || Shaders.isShadowPass || !mc.gameSettings.fpsCullInvisibleEntities || mc.theWorld == null || mc.thePlayer == null) {
            return false;
        }

        if (!(entity instanceof EntityLivingBase) || entity == mc.thePlayer || entity == mc.getRenderViewEntity() || entity.worldObj != mc.theWorld) {
            return false;
        }

        EntityOcclusionQuery query = QUERIES.computeIfAbsent(entity.getUniqueID(), EntityOcclusionQuery::new);

        if (query.isNeedsQuery()) {
            query.setQueryId(GL15.glGenQueries());
            query.setNeedsQuery(false);
            int queryTarget = OPENGL33 ? 35887 : 35092;
            GL15.glBeginQuery(queryTarget, query.getQueryId());
            RenderManager renderManager = mc.getRenderManager();
            renderOcclusionBox(entity.getEntityBoundingBox().expand(0.2, 0.2, 0.2).offset(-renderManager.renderPosX, -renderManager.renderPosY, -renderManager.renderPosZ));
            GL15.glEndQuery(queryTarget);
        }

        return query.isCulled();
    }

    public static void pollQueryResults() {
        if (mc.gameSettings == null || !mc.gameSettings.fpsCullInvisibleEntities) {
            releaseAll();
            return;
        }

        long currentTime = TimeUnit.NANOSECONDS.toMillis(System.nanoTime());

        for (EntityOcclusionQuery query : QUERIES.values()) {
            if (query.getQueryId() != 0) {
                long available = GL15.glGetQueryObjecti(query.getQueryId(), GL15.GL_QUERY_RESULT_AVAILABLE);

                if (available != 0L) {
                    query.setCulled(GL15.glGetQueryObjecti(query.getQueryId(), GL15.GL_QUERY_RESULT) == 0);
                    GL15.glDeleteQueries(query.getQueryId());
                    query.setQueryId(0);
                }
            }

            if (query.getQueryId() == 0 && currentTime - query.getLastQueryTime() > QUERY_INTERVAL_MS) {
                query.setLastQueryTime(currentTime);
                query.setNeedsQuery(true);
            }
        }

        if (cleanupCounter++ >= 120) {
            cleanupCounter = 0;
            cleanup();
        }
    }

    private static void cleanup() {
        if (mc.theWorld == null) {
            releaseAll();
            return;
        }

        HashSet<UUID> loadedUuids = new HashSet<>();

        for (Object object : mc.theWorld.loadedEntityList) {
            Entity entity = (Entity) object;

            if (entity != null) {
                loadedUuids.add(entity.getUniqueID());
            }
        }

        List<UUID> toRemove = new ArrayList<>();

        for (EntityOcclusionQuery query : QUERIES.values()) {
            if (!loadedUuids.contains(query.getEntityUuid())) {
                toRemove.add(query.getEntityUuid());

                if (query.getQueryId() != 0) {
                    GL15.glDeleteQueries(query.getQueryId());
                }
            }
        }

        for (UUID uuid : toRemove) {
            QUERIES.remove(uuid);
        }
    }

    private static void releaseAll() {
        if (QUERIES.isEmpty()) {
            return;
        }

        for (EntityOcclusionQuery query : QUERIES.values()) {
            if (query.getQueryId() != 0) {
                GL15.glDeleteQueries(query.getQueryId());
                query.setQueryId(0);
            }

            query.setNeedsQuery(true);
            query.setCulled(false);
        }

        QUERIES.clear();
    }
}
