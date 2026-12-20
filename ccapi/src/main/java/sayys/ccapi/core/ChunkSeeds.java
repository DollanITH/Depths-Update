package sayys.ccapi.core;

/** The chunk seeds of 1.12.2's population and bedrock: chunk coordinates mixed into a seed. */
public final class ChunkSeeds {
    private static final long X_MULTIPLIER = 341873128712L;
    private static final long Z_MULTIPLIER = 132897987541L;

    private ChunkSeeds() {}

    /**
     * Mixes chunk coordinates as 1.12.2 does before it adds the world seed.
     *
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @return the mixed coordinates
     */
    public static long mix(int chunkX, int chunkZ) {
        return (long) chunkX * X_MULTIPLIER + (long) chunkZ * Z_MULTIPLIER;
    }
}
