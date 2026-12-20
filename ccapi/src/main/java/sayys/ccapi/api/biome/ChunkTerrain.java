package sayys.ccapi.api.biome;

/**
 * The generated terrain of a chunk whose biomes are being filled, after carving and before population. A
 * {@link BiomeSource} that places biomes by depth reads the surface from it.
 */
public interface ChunkTerrain {
    /** Returns the chunk X coordinate. */
    int chunkX();

    /** Returns the chunk Z coordinate. */
    int chunkZ();

    /** Returns the lowest Y of the world. */
    int minY();

    /** Returns the height of the world in blocks. */
    int height();

    /**
     * Returns the surface of a column: the first Y above its topmost block that blocks motion, ignoring fluids, like
     * modern vanilla's {@code OCEAN_FLOOR_WG} heightmap.
     *
     * @param localX the X coordinate within the chunk, {@code 0} to {@code 15}
     * @param localZ the Z coordinate within the chunk, {@code 0} to {@code 15}
     * @return the Y, or {@link #minY()} for a column without such a block
     */
    int surfaceY(int localX, int localZ);
}
