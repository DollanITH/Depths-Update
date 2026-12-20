package sayys.ccapi.api.carver;

/**
 * Where a {@link Carver} marks what it carves in the chunk being generated. Caves &amp; Cliffs API fills the marked
 * blocks afterwards, through the dimension's aquifer.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.chunk.CarverOutput}.</p>
 */
public interface CarverOutput {
    /**
     * Marks a block as carved.
     *
     * @param x the X coordinate inside the chunk, 0 to 15
     * @param y the block Y coordinate, from {@link #minY()} to {@link #maxY()}
     * @param z the Z coordinate inside the chunk, 0 to 15
     */
    void carve(int x, int y, int z);

    /**
     * Returns the lowest Y that may be carved.
     *
     * @return the lowest Y, one above the bottom of the world
     */
    int minY();

    /**
     * Returns the highest Y that may be carved.
     *
     * @return the highest Y, 7 below the top of the world
     */
    int maxY();
}
