package sayys.ccapi.core.biome;

import com.google.common.hash.Hashing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.biome.BiomeResolver;
import sayys.ccapi.api.height.QuartPos;

/**
 * Turns quart biomes into block biomes with a seeded, fuzzed Voronoi lookup.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.biome.BiomeManager}: every block takes the
 * biome of the nearest of the eight surrounding quart corners, whose positions are jittered by a hash
 * of the zoom seed, so that biome borders are not aligned to the 4-block grid.</p>
 */
public final class BiomeManager {
    /** Quart coordinate of a chunk's center. */
    public static final int CHUNK_CENTER_QUART = QuartPos.fromBlock(8);

    /** How far below a block the lowest of the quart corners around it is looked up. */
    static final int CORNER_OFFSET = 2;

    private static final int ZOOM_BITS = 2;
    private static final int ZOOM = 1 << ZOOM_BITS;
    private static final int ZOOM_MASK = ZOOM - 1;
    private static final int FIDDLE_BUCKETS = 1024;
    private static final double FIDDLE_SCALE = 0.9;

    private final BiomeResolver noiseBiomeSource;
    private final long biomeZoomSeed;

    /**
     * Creates a manager.
     *
     * @param noiseBiomeSource the quart biomes
     * @param biomeZoomSeed the zoom seed, see {@link #obfuscateSeed(long)}
     */
    public BiomeManager(BiomeResolver noiseBiomeSource, long biomeZoomSeed) {
        this.noiseBiomeSource = noiseBiomeSource;
        this.biomeZoomSeed = biomeZoomSeed;
    }

    /**
     * Derives the zoom seed from a world seed.
     *
     * @param seed the world seed
     * @return the first 64 bits of the SHA-256 hash of the seed
     */
    public static long obfuscateSeed(long seed) {
        return Hashing.sha256().hashLong(seed).asLong();
    }

    /**
     * Returns the biome of a block.
     *
     * @param pos the block position
     * @return the biome
     */
    public Biome getBiome(BlockPos pos) {
        return this.getBiome(pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Returns the biome of a block.
     *
     * @param x the block X coordinate
     * @param y the block Y coordinate
     * @param z the block Z coordinate
     * @return the biome
     */
    public Biome getBiome(int x, int y, int z) {
        int absX = x - CORNER_OFFSET;
        int absY = y - CORNER_OFFSET;
        int absZ = z - CORNER_OFFSET;
        int parentX = absX >> ZOOM_BITS;
        int parentY = absY >> ZOOM_BITS;
        int parentZ = absZ >> ZOOM_BITS;
        double fractX = (double) (absX & ZOOM_MASK) / ZOOM;
        double fractY = (double) (absY & ZOOM_MASK) / ZOOM;
        double fractZ = (double) (absZ & ZOOM_MASK) / ZOOM;
        int minI = 0;
        double minFiddledDistance = Double.POSITIVE_INFINITY;

        for (int i = 0; i < 8; i++) {
            boolean xEven = (i & 4) == 0;
            boolean yEven = (i & 2) == 0;
            boolean zEven = (i & 1) == 0;
            int cornerX = xEven ? parentX : parentX + 1;
            int cornerY = yEven ? parentY : parentY + 1;
            int cornerZ = zEven ? parentZ : parentZ + 1;
            double distanceX = xEven ? fractX : fractX - 1.0;
            double distanceY = yEven ? fractY : fractY - 1.0;
            double distanceZ = zEven ? fractZ : fractZ - 1.0;
            double next = getFiddledDistance(
                this.biomeZoomSeed,
                cornerX,
                cornerY,
                cornerZ,
                distanceX,
                distanceY,
                distanceZ
            );

            if (minFiddledDistance > next) {
                minI = i;
                minFiddledDistance = next;
            }
        }

        int biomeX = (minI & 4) == 0 ? parentX : parentX + 1;
        int biomeY = (minI & 2) == 0 ? parentY : parentY + 1;
        int biomeZ = (minI & 1) == 0 ? parentZ : parentZ + 1;

        return this.noiseBiomeSource.getNoiseBiome(biomeX, biomeY, biomeZ);
    }

    /**
     * Returns the quart biome containing a continuous position, without zoom.
     *
     * @param x the X coordinate
     * @param y the Y coordinate
     * @param z the Z coordinate
     * @return the biome
     */
    public Biome getNoiseBiomeAtPosition(double x, double y, double z) {
        return this.getNoiseBiomeAtQuart(
            QuartPos.fromBlock(MathHelper.floor(x)),
            QuartPos.fromBlock(MathHelper.floor(y)),
            QuartPos.fromBlock(MathHelper.floor(z))
        );
    }

    /**
     * Returns the quart biome containing a block, without zoom.
     *
     * @param pos the block position
     * @return the biome
     */
    public Biome getNoiseBiomeAtPosition(BlockPos pos) {
        return this.getNoiseBiomeAtQuart(
            QuartPos.fromBlock(pos.getX()),
            QuartPos.fromBlock(pos.getY()),
            QuartPos.fromBlock(pos.getZ())
        );
    }

    /**
     * Returns the biome of a quart.
     *
     * @param quartX the quart X coordinate
     * @param quartY the quart Y coordinate
     * @param quartZ the quart Z coordinate
     * @return the biome
     */
    public Biome getNoiseBiomeAtQuart(int quartX, int quartY, int quartZ) {
        return this.noiseBiomeSource.getNoiseBiome(quartX, quartY, quartZ);
    }

    private static double getFiddledDistance(
        long seed,
        int xRandom,
        int yRandom,
        int zRandom,
        double distanceX,
        double distanceY,
        double distanceZ
    ) {
        long rval = LinearCongruentialGenerator.next(seed, xRandom);
        rval = LinearCongruentialGenerator.next(rval, yRandom);
        rval = LinearCongruentialGenerator.next(rval, zRandom);
        rval = LinearCongruentialGenerator.next(rval, xRandom);
        rval = LinearCongruentialGenerator.next(rval, yRandom);
        rval = LinearCongruentialGenerator.next(rval, zRandom);
        double fiddleX = getFiddle(rval);
        rval = LinearCongruentialGenerator.next(rval, seed);
        double fiddleY = getFiddle(rval);
        rval = LinearCongruentialGenerator.next(rval, seed);
        double fiddleZ = getFiddle(rval);

        return square(distanceZ + fiddleZ) + square(distanceY + fiddleY) + square(distanceX + fiddleX);
    }

    private static double getFiddle(long rval) {
        double uniform = (double) Math.floorMod(rval >> 24, FIDDLE_BUCKETS) / FIDDLE_BUCKETS;

        return (uniform - 0.5) * FIDDLE_SCALE;
    }

    private static double square(double value) {
        return value * value;
    }
}
