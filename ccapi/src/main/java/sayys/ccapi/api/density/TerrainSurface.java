package sayys.ccapi.api.density;

/**
 * Estimates where a generator's terrain surface lies, as modern vanilla's {@code preliminary_surface_level}: the Y of
 * the highest solid block in a column before surface blocks and carvers.
 *
 * <p>Compute it from the generator's noises or height map, never from chunks: it must give the same value whichever
 * chunk is being generated. It is sampled at the quart corners of every generated chunk, so cache what is costly.</p>
 */
@FunctionalInterface
public interface TerrainSurface {
    /**
     * Returns the surface of a column.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the Y of the highest solid block before surface blocks and carvers
     */
    int surfaceAt(int x, int z);
}
