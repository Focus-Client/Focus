package unlegit.focus.utilities.impl.player;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;

public class EnumFacingUtils {

    public EnumFacing enumFacing;
    private final Vec3 offset;

    public EnumFacingUtils(EnumFacing enumFacing, Vec3 offset) {
        this.enumFacing = enumFacing;
        this.offset = offset;
    }

    public EnumFacing getEnumFacing() {
        return enumFacing;
    }

    public Vec3 getOffset() {
        return offset;
    }
}
