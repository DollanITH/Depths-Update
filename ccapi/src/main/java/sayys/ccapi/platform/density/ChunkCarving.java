package sayys.ccapi.platform.density;

import java.util.Arrays;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.SectionPos;

/**
 * The carving of the chunk being generated on this thread, shared by the density carver and 1.12.2's cave and
 * ravine carvers: the chunk's aquifer, and its water before any carving, so that fluid one carver places does not
 * stop another.
 *
 * <p>The first carver to work on a chunk creates it and the others reuse it; the chunk provider ends it once the
 * chunk is generated.</p>
 */
public final class ChunkCarving {
    private static final ThreadLocal<ChunkCarving> CURRENT = new ThreadLocal<>();
    private static final int MIN_FLUID_TICK_CAPACITY = 16;

    private final World world;
    private final int chunkX;
    private final int chunkZ;
    private final @Nullable WaterColumns water;
    private final @Nullable NoiseAquifer aquifer;
    private final int lavaLevel;
    private final int aquiferMaxY;
    private final boolean carverAquifer;
    private long[] fluidTicks = new long[0];
    private int fluidTickCount;

    ChunkCarving(
        World world,
        int chunkX,
        int chunkZ,
        @Nullable WaterColumns water,
        @Nullable NoiseAquifer aquifer,
        int lavaLevel,
        int aquiferMaxY,
        boolean carverAquifer
    ) {
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.water = water;
        this.aquifer = aquifer;
        this.lavaLevel = lavaLevel;
        this.aquiferMaxY = aquiferMaxY;
        this.carverAquifer = carverAquifer;
    }

    /** The carving of a chunk on this thread, if one has started. */
    static @Nullable ChunkCarving current(World world, int chunkX, int chunkZ) {
        ChunkCarving carving = CURRENT.get();

        return carving != null && carving.world == world && carving.chunkX == chunkX && carving.chunkZ == chunkZ
            ? carving
            : null;
    }

    static void start(ChunkCarving carving) {
        CURRENT.set(carving);
    }

    /** Drops a carving left on this thread by a generation that did not end it. Called by Caves &amp; Cliffs API. */
    public static void discard() {
        CURRENT.remove();
        MaterialPlacements.end();
    }

    /** Ends the carving of the chunk being generated on this thread. Called by Caves &amp; Cliffs API. */
    public static void end() {
        ChunkCarving carving = CURRENT.get();
        CURRENT.remove();
        MaterialPlacements.end();

        if (carving != null && carving.fluidTickCount > 0) {
            AquiferFluidTicks.add(
                carving.world,
                carving.chunkX,
                carving.chunkZ,
                Arrays.copyOf(carving.fluidTicks, carving.fluidTickCount)
            );
        }
    }

    @Nullable
    WaterColumns water() {
        return this.water;
    }

    @Nullable
    NoiseAquifer aquifer() {
        return this.aquifer;
    }

    int aquiferMaxY() {
        return this.aquiferMaxY;
    }

    /** Whether 1.12.2's carvers use the aquifer in this chunk. */
    boolean usedByCarvers() {
        return this.carverAquifer && this.aquifer != null;
    }

    /**
     * Whether 1.12.2's carvers leave a block at a Y to the aquifer: from the lava level up to the aquifer's ceiling,
     * in worlds whose policy lets carvers use it.
     *
     * @param y the block Y coordinate
     * @return {@code true} if the aquifer decides
     */
    public boolean decides(int y) {
        return this.carverAquifer && this.aquifer != null && y >= this.lavaLevel && y <= this.aquiferMaxY;
    }

    /**
     * What a carved block becomes, as modern vanilla's carvers ask the aquifer with a density of {@code 0}.
     *
     * @param x the X coordinate inside the chunk
     * @param y the block Y coordinate, one {@link #decides} accepts
     * @param z the Z coordinate inside the chunk
     * @return air or a fluid, or {@code null} to leave the block as a barrier
     */
    public @Nullable IBlockState substance(int x, int y, int z) {
        return this.decide(x, y, z, 0.0);
    }

    /**
     * What a carved block becomes at a density, recording fluid that may flow for a tick once the chunk populates.
     */
    @Nullable
    IBlockState decide(int x, int y, int z, double density) {
        if (this.aquifer == null) {
            return null;
        }

        int worldX = SectionPos.sectionToBlockCoord(this.chunkX) + x;
        int worldZ = SectionPos.sectionToBlockCoord(this.chunkZ) + z;
        IBlockState substance = this.aquifer.computeSubstance(worldX, y, worldZ, density);

        if (substance != null && substance.getMaterial().isLiquid() && this.aquifer.shouldScheduleFluidUpdate()) {
            if (this.fluidTickCount == this.fluidTicks.length) {
                this.fluidTicks = Arrays.copyOf(
                    this.fluidTicks,
                    Math.max(MIN_FLUID_TICK_CAPACITY, this.fluidTicks.length * 2)
                );
            }

            this.fluidTicks[this.fluidTickCount++] = new BlockPos(worldX, y, worldZ).toLong();
        }

        return substance;
    }

    /**
     * Whether a block of the chunk held water before any carving: the water 1.12.2's carvers keep clear of.
     *
     * @param x the X coordinate inside the chunk
     * @param y the block Y coordinate
     * @param z the Z coordinate inside the chunk
     * @return {@code true} if it did
     */
    public boolean wasWater(int x, int y, int z) {
        return this.water != null && this.water.contains(x, y, z);
    }
}
