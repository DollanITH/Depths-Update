package sayys.ccapi.api.noise;

/**
 * Creates sources for positions and names from one seed, so that each position or named noise gets its own
 * sequence regardless of the order they are asked for.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.PositionalRandomFactory}.</p>
 */
public interface PositionalRandomFactory {
    /** Returns the source of a position. */
    RandomSource at(int x, int y, int z);

    /** Returns the source of a name, such as a noise id. */
    RandomSource fromHashOf(String name);

    /** Returns the source of a seed. */
    RandomSource fromSeed(long seed);

    /** Mixes block coordinates into a seed, as modern vanilla's {@code Mth#getSeed}. */
    static long seedOf(int x, int y, int z) {
        return PositionSeeds.of(x, y, z);
    }
}
