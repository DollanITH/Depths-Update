package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

/**
 * Keeps a position within a range of heights relative to the surface of its column, for example to keep a cave
 * feature at least some blocks below the surface.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.SurfaceRelativeThresholdFilter}.</p>
 *
 * @param heightmap the surface
 * @param minInclusive the lowest offset from the surface height
 * @param maxInclusive the highest offset from the surface height
 */
public record SurfaceRelativeThresholdFilter(Heightmap heightmap, int minInclusive, int maxInclusive)
    implements
        PlacementFilter {
    public SurfaceRelativeThresholdFilter {
        Objects.requireNonNull(heightmap, "heightmap");
    }

    /**
     * Returns a filter keeping positions within a range relative to a surface.
     *
     * @param heightmap the surface
     * @param minInclusive the lowest offset from the surface height
     * @param maxInclusive the highest offset from the surface height
     */
    public static SurfaceRelativeThresholdFilter of(Heightmap heightmap, int minInclusive, int maxInclusive) {
        return new SurfaceRelativeThresholdFilter(heightmap, minInclusive, maxInclusive);
    }

    @Override
    public boolean shouldPlace(PlacementContext context, Random random, BlockPos origin) {
        long surfaceY = context.getHeight(this.heightmap, origin.getX(), origin.getZ());

        return surfaceY + this.minInclusive <= origin.getY() && origin.getY() <= surfaceY + this.maxInclusive;
    }
}
