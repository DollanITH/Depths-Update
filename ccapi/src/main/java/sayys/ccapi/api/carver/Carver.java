package sayys.ccapi.api.carver;

import java.util.Random;

import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.HeightProvider;
import sayys.ccapi.api.placement.WorldGenerationContext;
import sayys.ccapi.core.TunnelShape;

/**
 * Shapes tunnels or canyons from a start chunk and marks what lies in the chunk being generated in a
 * {@link CarverOutput}. Register carvers with {@link Carvers}.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.carver.WorldCarver}. A carver only marks blocks;
 * Caves &amp; Cliffs API fills them with air, water or lava. With the same seed, {@link CaveCarver} and
 * {@link CanyonCarver} shape exactly what modern vanilla's do.</p>
 */
public interface Carver {
    /**
     * Returns how many chunks from its start a carver may reach.
     *
     * @return modern vanilla's 4
     */
    default int range() {
        return 4;
    }

    /**
     * Returns the chance of a chunk to start this carver.
     *
     * @return the chance, 0 to 1
     */
    float probability();

    /** Returns the heights it starts at. */
    HeightProvider height();

    /**
     * Returns the same carver with another start chance, as the policy sets it.
     *
     * @param probability the chance, 0 to 1
     */
    Carver withProbability(float probability);

    /**
     * Returns the same carver with other start heights, as the policy sets them.
     *
     * @param height the start heights
     */
    Carver withHeight(HeightProvider height);

    /**
     * Rolls whether the chunk this random is seeded for starts the carver.
     *
     * @param random the random of the start chunk
     */
    default boolean isStartChunk(Random random) {
        return random.nextFloat() <= this.probability();
    }

    /**
     * Shapes what a start chunk carves into the chunk being generated.
     *
     * @param context the vertical extent of the world
     * @param random the random of the start chunk, after {@link #isStartChunk}
     * @param chunk the chunk being generated
     * @param source the start chunk
     * @param output where to mark the carved blocks of {@code chunk}
     */
    void carve(WorldGenerationContext context, Random random, ChunkPos chunk, ChunkPos source, CarverOutput output);

    /**
     * Marks the blocks of an ellipsoid that lie in a chunk, as modern vanilla's carvers carve each step.
     *
     * @param chunk the chunk being generated
     * @param x the centre X
     * @param y the centre Y
     * @param z the centre Z
     * @param horizontalRadius the radius across
     * @param verticalRadius the radius up and down
     * @param output where to mark
     * @param skip which blocks of the ellipsoid to leave, by their position relative to its radii
     */
    static void carveEllipsoid(
        ChunkPos chunk,
        double x,
        double y,
        double z,
        double horizontalRadius,
        double verticalRadius,
        CarverOutput output,
        SkipChecker skip
    ) {
        double centerX = chunk.getXStart() + SectionPos.SECTION_HALF_SIZE;
        double centerZ = chunk.getZStart() + SectionPos.SECTION_HALF_SIZE;
        double maxDelta = SectionPos.SECTION_SIZE + horizontalRadius * 2.0;

        if (Math.abs(x - centerX) > maxDelta || Math.abs(z - centerZ) > maxDelta) {
            return;
        }

        int chunkMinX = chunk.getXStart();
        int chunkMinZ = chunk.getZStart();
        int minXIndex = Math.max(MathHelper.floor(x - horizontalRadius) - chunkMinX - 1, 0);
        int maxXIndex = Math.min(MathHelper.floor(x + horizontalRadius) - chunkMinX, SectionPos.SECTION_MAX_INDEX);
        int minY = Math.max(MathHelper.floor(y - verticalRadius) - 1, output.minY());
        int maxY = Math.min(MathHelper.floor(y + verticalRadius) + 1, output.maxY());
        int minZIndex = Math.max(MathHelper.floor(z - horizontalRadius) - chunkMinZ - 1, 0);
        int maxZIndex = Math.min(MathHelper.floor(z + horizontalRadius) - chunkMinZ, SectionPos.SECTION_MAX_INDEX);

        for (int xIndex = minXIndex; xIndex <= maxXIndex; xIndex++) {
            double relativeX = (chunkMinX + xIndex + 0.5 - x) / horizontalRadius;

            for (int zIndex = minZIndex; zIndex <= maxZIndex; zIndex++) {
                double relativeZ = (chunkMinZ + zIndex + 0.5 - z) / horizontalRadius;

                if (relativeX * relativeX + relativeZ * relativeZ >= 1.0) {
                    continue;
                }

                for (int worldY = maxY; worldY > minY; worldY--) {
                    double relativeY = (worldY - 0.5 - y) / verticalRadius;

                    if (!skip.shouldSkip(relativeX, relativeY, relativeZ, worldY)) {
                        output.carve(xIndex, worldY, zIndex);
                    }
                }
            }
        }
    }

    /**
     * Tests whether a tunnel can still reach a chunk with the steps it has left, as modern vanilla checks.
     *
     * @param chunk the chunk being generated
     * @param x the tunnel's X
     * @param z the tunnel's Z
     * @param totalSteps the tunnel's steps
     * @param thickness the tunnel's thickness
     */
    static boolean canReach(ChunkPos chunk, double x, double z, int currentStep, int totalSteps, float thickness) {
        double offsetX = x - (chunk.getXStart() + SectionPos.SECTION_HALF_SIZE);
        double offsetZ = z - (chunk.getZStart() + SectionPos.SECTION_HALF_SIZE);
        double remaining = totalSteps - currentStep;
        double reach = thickness + TunnelShape.REACH_PADDING + SectionPos.SECTION_SIZE;

        return offsetX * offsetX + offsetZ * offsetZ - remaining * remaining <= reach * reach;
    }

    /** Which blocks of an ellipsoid stay. */
    @FunctionalInterface
    interface SkipChecker {
        /**
         * Tests whether a block stays.
         *
         * @param relativeX the block's X relative to the horizontal radius
         * @param relativeY the block's Y relative to the vertical radius
         * @param relativeZ the block's Z relative to the horizontal radius
         * @param y the block's Y
         */
        boolean shouldSkip(double relativeX, double relativeY, double relativeZ, int y);
    }
}
