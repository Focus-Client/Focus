package unlegit.focus.utilities.impl.render.culling;

import java.util.ConcurrentModificationException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

public class EntityVisibilityTask implements Runnable {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static boolean started;
    private final OcclusionCulling occlusionCulling = new OcclusionCulling(128);
    private final Position camera = new Position(0.0, 0.0, 0.0);
    private final Position min = new Position(0.0, 0.0, 0.0);
    private final Position max = new Position(0.0, 0.0, 0.0);

    public static void start() {
        if (started) {
            return;
        }

        started = true;
        Thread thread = new Thread(new EntityVisibilityTask(), "Focus Entity Culling");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    @Override
    public void run() {
        while (true) {
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                return;
            }

            try {
                GameSettings settings = mc.gameSettings;

                if (mc.theWorld == null || mc.thePlayer == null || settings == null
                        || (!settings.fpsCullDistantEntities && !settings.fpsCullInvisibleEntities)) {
                    clearEntities();
                    clearTileEntities();
                    continue;
                }

                this.camera.set(
                        mc.getRenderManager().renderPosX,
                        mc.getRenderManager().renderPosY + mc.thePlayer.getEyeHeight(),
                        mc.getRenderManager().renderPosZ
                );
                this.occlusionCulling.resetCache();
                this.cullEntities(settings);
                this.cullTileEntities(settings);
            } catch (Throwable ignored) {
            }
        }
    }

    private void cullEntities(GameSettings settings) {
        boolean spectator = mc.thePlayer.isSpectator();
        float cullDistance = settings.fpsEntityCullDistance;

        try {
            for (Object object : mc.theWorld.loadedEntityList) {
                Entity entity = (Entity) object;

                if (entity == null) {
                    continue;
                }

                if (spectator || entity instanceof EntityArmorStand
                        || entity == mc.thePlayer || entity == mc.getRenderViewEntity()) {
                    entity.culled = false;
                    continue;
                }

                if (settings.fpsCullDistantEntities && entity.getDistanceToEntity(mc.thePlayer) > cullDistance) {
                    entity.culled = true;
                    continue;
                }

                if (!settings.fpsCullInvisibleEntities) {
                    entity.culled = false;
                    continue;
                }

                AxisAlignedBB bb = entity.getEntityBoundingBox();

                if (bb.maxX - bb.minX > 50.0 || bb.maxY - bb.minY > 50.0 || bb.maxZ - bb.minZ > 50.0) {
                    entity.culled = false;
                    continue;
                }

                this.min.set(bb.minX, bb.minY, bb.minZ);
                this.max.set(bb.maxX, bb.maxY, bb.maxZ);
                entity.culled = !this.occlusionCulling.isOccluded(this.min, this.max, this.camera);
            }
        } catch (NullPointerException | ConcurrentModificationException ignored) {
        }
    }

    private void cullTileEntities(GameSettings settings) {
        boolean spectator = mc.thePlayer.isSpectator();
        double cullDistanceSq = (double) settings.fpsEntityCullDistance * settings.fpsEntityCullDistance;

        try {
            for (Object object : mc.theWorld.loadedTileEntityList) {
                TileEntity tileEntity = (TileEntity) object;

                if (tileEntity == null) {
                    continue;
                }

                if (spectator) {
                    tileEntity.culled = false;
                    continue;
                }

                if (settings.fpsCullDistantEntities
                        && tileEntity.getDistanceSq(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ) > cullDistanceSq) {
                    tileEntity.culled = true;
                    continue;
                }

                if (!settings.fpsCullInvisibleEntities) {
                    tileEntity.culled = false;
                    continue;
                }

                BlockPos pos = tileEntity.getPos();

                if (pos == null) {
                    tileEntity.culled = false;
                    continue;
                }

                this.min.set(pos.getX(), pos.getY(), pos.getZ());
                this.max.set(pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0);
                tileEntity.culled = !this.occlusionCulling.isOccluded(this.min, this.max, this.camera);
            }
        } catch (NullPointerException | ConcurrentModificationException ignored) {
        }
    }

    private void clearEntities() {
        if (mc.theWorld == null) {
            return;
        }

        try {
            for (Object object : mc.theWorld.loadedEntityList) {
                Entity entity = (Entity) object;

                if (entity != null) {
                    entity.culled = false;
                }
            }
        } catch (NullPointerException | ConcurrentModificationException ignored) {
        }
    }

    private void clearTileEntities() {
        if (mc.theWorld == null) {
            return;
        }

        try {
            for (Object object : mc.theWorld.loadedTileEntityList) {
                TileEntity tileEntity = (TileEntity) object;

                if (tileEntity != null) {
                    tileEntity.culled = false;
                }
            }
        } catch (NullPointerException | ConcurrentModificationException ignored) {
        }
    }
}
