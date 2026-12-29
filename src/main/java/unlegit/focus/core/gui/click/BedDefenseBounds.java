package unlegit.focus.core.gui.click;

import unlegit.focus.modules.impl.player.beddefense.BedDefensePlacement;
import unlegit.focus.modules.impl.player.beddefense.BedDefensePreset;

public final class BedDefenseBounds {

    public final float minX;
    public final float minY;
    public final float minZ;
    public final float maxX;
    public final float maxY;
    public final float maxZ;

    private BedDefenseBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public static BedDefenseBounds of(BedDefensePreset preset) {
        float minX = 0.0F;
        float minY = 0.0F;
        float minZ = 0.0F;
        float maxX = 1.0F;
        float maxY = 1.0F;
        float maxZ = 2.0F;
        for (BedDefensePlacement block : preset.placements) {
            minX = Math.min(minX, (float) block.x);
            minY = Math.min(minY, (float) block.y);
            minZ = Math.min(minZ, (float) block.z);
            maxX = Math.max(maxX, (float) block.x + 1.0F);
            maxY = Math.max(maxY, (float) block.y + 1.0F);
            maxZ = Math.max(maxZ, (float) block.z + 1.0F);
        }
        return new BedDefenseBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public float fitScale(float maxWidth, float maxHeight) {
        float dz = maxZ - minZ;
        float dx = maxX - minX;
        float diagonal = (float) Math.sqrt(dx * dx + dz * dz);
        float scaleW = diagonal < 1.0F ? maxWidth : maxWidth / diagonal;
        float projected = (maxY - minY) + diagonal * 0.55F;
        float scaleH = projected < 1.0F ? maxHeight : maxHeight / projected;
        return Math.min(Math.min(scaleW, scaleH), 18.0F);
    }
}
