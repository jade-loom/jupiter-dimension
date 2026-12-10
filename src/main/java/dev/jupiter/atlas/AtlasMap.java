package dev.jupiter.atlas;

import net.minecraft.util.math.BlockPos;

/** Converts planet longitude and latitude to an area centered on Jupiter's arrival portal. */
public final class AtlasMap {
    public static final int RANGE = 1024;
    private static final int AXIS_SIZE = 2 * RANGE + 1;
    private static final int FIRST_SURFACE_BUTTON = 16;

    private AtlasMap() {}

    public static double longitude(int x) {
        return x * Math.PI / RANGE;
    }

    public static double latitude(int z) {
        return z * (-Math.PI / 2) / RANGE;
    }

    public static int surfaceButton(double longitude, double latitude) {
        int x = (int) Math.round(longitude * RANGE / Math.PI);
        int z = (int) Math.round(latitude * (-2 * RANGE) / Math.PI);
        return FIRST_SURFACE_BUTTON + (x + RANGE) * AXIS_SIZE + z + RANGE;
    }

    static BlockPos surfacePosition(int button) {
        int encoded = button - FIRST_SURFACE_BUTTON;
        if (button < FIRST_SURFACE_BUTTON || encoded >= AXIS_SIZE * AXIS_SIZE) {
            return null;
        }
        return new BlockPos(encoded / AXIS_SIZE - RANGE, 0, encoded % AXIS_SIZE - RANGE);
    }

    static boolean contains(BlockPos pos) {
        return Math.abs(pos.getX()) <= RANGE && Math.abs(pos.getZ()) <= RANGE;
    }
}
