package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;

/**
 * What placement modifiers and features see of the world they generate in.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.PlacementContext}, which also
 * serves as the vertical extent; here that is {@link #generation()}.</p>
 */
public final class PlacementContext {
    private final World world;
    private final WorldGenerationContext generation;
    private final @Nullable Predicate<Biome> biomes;
    private final @Nullable WritableArea area;

    /**
     * Creates a context.
     *
     * @param generation the world's vertical extent
     * @param biomes the biomes of the registered feature being placed, for {@link BiomeFilter}; {@code null}
     *     outside a registered feature
     */
    public PlacementContext(World world, WorldGenerationContext generation, @Nullable Predicate<Biome> biomes) {
        this(world, generation, biomes, null);
    }

    /**
     * Creates a context limited to an area, as Caves &amp; Cliffs API places registered features while a chunk is
     * populated.
     *
     * @param generation the world's vertical extent
     * @param biomes the biomes of the registered feature being placed, for {@link BiomeFilter}; {@code null}
     *     outside a registered feature
     * @param area the columns features may read and write, or {@code null} for no limit
     */
    public PlacementContext(
        World world,
        WorldGenerationContext generation,
        @Nullable Predicate<Biome> biomes,
        @Nullable WritableArea area
    ) {
        this.world = Objects.requireNonNull(world, "world");
        this.generation = Objects.requireNonNull(generation, "generation");
        this.biomes = biomes;
        this.area = area;
    }

    /** Creates a context outside a registered feature, in which {@link BiomeFilter} cannot be used. */
    public static PlacementContext of(World world) {
        return new PlacementContext(world, WorldGenerationContext.of(world), null);
    }

    /** Returns the world. */
    public World world() {
        return this.world;
    }

    /** Returns the world's vertical extent. */
    public WorldGenerationContext generation() {
        return this.generation;
    }

    /**
     * Returns the biomes of the registered feature being placed.
     *
     * @return the biome test, or {@code null} outside a registered feature
     */
    public @Nullable Predicate<Biome> biomes() {
        return this.biomes;
    }

    /**
     * Returns the columns features may read and write.
     *
     * @return the area, or {@code null} where placement is not limited, outside population
     */
    public @Nullable WritableArea area() {
        return this.area;
    }

    /**
     * Tests whether a feature may read and write a position.
     *
     * @return {@code true} inside the area, or everywhere without one
     */
    public boolean isWritable(BlockPos pos) {
        return this.area == null || this.area.contains(pos);
    }

    /**
     * Tests whether a feature may read and write a position and the blocks at its four sides.
     *
     * @return {@code true} if the position and its four sides are inside the area, or everywhere without one
     */
    public boolean isWritableWithSides(BlockPos pos) {
        if (!this.isWritable(pos)) {
            return false;
        }

        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            if (!this.isWritable(pos.offset(facing))) {
                return false;
            }
        }

        return true;
    }

    /** Returns the lowest Y of the world. */
    public int getMinY() {
        return this.generation.minY();
    }

    /**
     * Returns the height of a column on a heightmap.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the first Y above the surface
     */
    public int getHeight(Heightmap heightmap, int x, int z) {
        return heightmap.getHeight(this.world, x, z);
    }

    /**
     * Tests whether the height of a column on a heightmap is at least a Y, as {@code getHeight(heightmap, x, z) >= y},
     * without scanning the column above the surface when the Y lies below it.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @param y the Y to compare with
     */
    public boolean isHeightAtLeast(Heightmap heightmap, int x, int z, int y) {
        return heightmap.isHeightAtLeast(this.world, x, z, y);
    }

    /** Returns the block state at a position. */
    public IBlockState getBlockState(BlockPos pos) {
        return this.world.getBlockState(pos);
    }
}
