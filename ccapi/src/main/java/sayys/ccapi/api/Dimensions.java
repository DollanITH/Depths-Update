package sayys.ccapi.api;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import net.minecraft.world.World;

/**
 * The dimensions a registration applies in, for every registry of Caves &amp; Cliffs API.
 *
 * <p>Prefer the first three forms: they can be printed, compared and written to a file. {@link #matching} is for what
 * cannot be listed, such as dimensions a mod creates at run time.</p>
 *
 * <pre>{@code
 * Dimensions.of(0)                            // the Overworld
 * Dimensions.of(0, -1)                        // the Overworld and the Nether
 * Dimensions.all()                            // every dimension
 * Dimensions.worldTypes("default", "amplified")
 * Dimensions.matching(world -> world.provider instanceof ExampleProvider)
 * }</pre>
 */
public sealed interface Dimensions {
    /**
     * Returns every dimension.
     *
     * @return the scope
     */
    static Dimensions all() {
        return All.INSTANCE;
    }

    /**
     * Returns the dimensions of some ids.
     *
     * @param dimensionIds the dimension ids, at least one
     * @return the scope
     * @throws IllegalArgumentException if no id is given
     */
    static Dimensions of(int... dimensionIds) {
        return new Ids(IntStream.of(dimensionIds).boxed().collect(Collectors.toUnmodifiableSet()));
    }

    /**
     * Returns the dimensions of the worlds of some world types, by the name {@code WorldType#getName()} returns.
     *
     * @param names the world types' names, in any case, at least one
     * @return the scope
     * @throws IllegalArgumentException if no name is given
     */
    static Dimensions worldTypes(String... names) {
        return new WorldTypes(
            Arrays.stream(names).map(name -> name.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet())
        );
    }

    /**
     * Returns the dimensions a test accepts, for what cannot be listed. Prefer the other forms where they fit: only
     * they can be shown to players and written to a file.
     *
     * @return the scope
     */
    static Dimensions matching(Predicate<World> test) {
        return new Matching(test);
    }

    /**
     * Tests whether a world is in this scope.
     *
     * @return {@code true} if the registration applies there
     */
    boolean contains(World world);

    /** Every dimension. */
    enum All implements Dimensions {
        INSTANCE;

        @Override
        public boolean contains(World world) {
            return true;
        }

        @Override
        public String toString() {
            return "all dimensions";
        }
    }

    /**
     * The dimensions of some ids.
     *
     * @param ids the dimension ids, not empty
     */
    record Ids(Set<Integer> ids) implements Dimensions {
        public Ids {
            ids = Set.copyOf(ids);

            if (ids.isEmpty()) {
                throw new IllegalArgumentException("Name at least one dimension");
            }
        }

        @Override
        public boolean contains(World world) {
            return this.ids.contains(world.provider.getDimension());
        }

        @Override
        public String toString() {
            return (this.ids.size() == 1 ? "dimension " : "dimensions ") + new TreeSet<>(this.ids).stream()
                .map(String::valueOf)
                .collect(Collectors.joining(", "));
        }
    }

    /**
     * The dimensions of the worlds of some world types.
     *
     * @param names the world types' names, lowercase, not empty
     */
    record WorldTypes(Set<String> names) implements Dimensions {
        public WorldTypes {
            names = Set.copyOf(names);

            if (names.isEmpty()) {
                throw new IllegalArgumentException("Name at least one world type");
            }
        }

        @Override
        public boolean contains(World world) {
            return this.names.contains(world.getWorldInfo().getTerrainType().getName().toLowerCase(Locale.ROOT));
        }

        @Override
        public String toString() {
            return (this.names.size() == 1 ? "world type " : "world types ") + String.join(
                ", ",
                new TreeSet<>(this.names)
            );
        }
    }

    /** The dimensions a mod's test accepts. */
    record Matching(Predicate<World> test) implements Dimensions {
        public Matching {
            Objects.requireNonNull(test, "test");
        }

        @Override
        public boolean contains(World world) {
            return this.test.test(world);
        }

        @Override
        public String toString() {
            return "dimensions the mod decides";
        }
    }
}
