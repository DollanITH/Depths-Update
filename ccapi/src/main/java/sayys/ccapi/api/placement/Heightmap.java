package sayys.ccapi.api.placement;

import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.SectionPos;

/**
 * The surfaces modern vanilla tracks as heightmaps, computed by scanning a column from its top.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.Heightmap.Types}. 1.12.2 keeps only a light
 * height map, so the column is scanned instead; the heights follow modern vanilla's definitions.</p>
 */
public enum Heightmap {
    /** The topmost block that is not air. */
    WORLD_SURFACE(state -> state.getMaterial() != Material.AIR),
    /** The topmost block that blocks motion, ignoring fluids. */
    OCEAN_FLOOR(state -> state.getMaterial().blocksMovement()),
    /** The topmost block that blocks motion or holds a fluid. */
    MOTION_BLOCKING(state -> state.getMaterial().blocksMovement() || state.getMaterial().isLiquid()),
    /** The topmost block that blocks motion or holds a fluid, ignoring leaves. */
    MOTION_BLOCKING_NO_LEAVES(
        state -> (state.getMaterial().blocksMovement() || state.getMaterial().isLiquid())
            && state.getMaterial() != Material.LEAVES
    );

    private final Predicate<IBlockState> isOpaque;

    Heightmap(Predicate<IBlockState> isOpaque) {
        this.isOpaque = isOpaque;
    }

    /**
     * Tests whether a block counts for this heightmap.
     *
     * @param state the block state
     * @return {@code true} if the surface can lie on it
     */
    public boolean isOpaque(IBlockState state) {
        return this.isOpaque.test(state);
    }

    /**
     * Returns the height of a column: the Y above its topmost matching block, or the world's lowest Y if no block
     * matches. Loads the column's chunk.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @return the first Y above the surface
     */
    public int getHeight(World world, int x, int z) {
        Chunk chunk = world.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        int minY = CCAPI.getHeightInfo(world).minY();
        int localX = SectionPos.sectionRelative(x);
        int localZ = SectionPos.sectionRelative(z);

        for (int y = chunk.getTopFilledSegment() + SectionPos.SECTION_MAX_INDEX; y >= minY; y--) {
            if (this.isOpaque(chunk.getBlockState(localX, y, localZ))) {
                return y + 1;
            }
        }

        return minY;
    }

    /**
     * Tests whether the height of a column is at least a Y, as {@code getHeight(world, x, z) >= y}, reading only the
     * blocks from {@code y - 1} up: a position underground is answered by the first block. Loads the column's chunk.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     * @param y the Y to compare with
     */
    public boolean isHeightAtLeast(World world, int x, int z, int y) {
        int minY = CCAPI.getHeightInfo(world).minY();

        if (y <= minY) {
            return true;
        }

        Chunk chunk = world.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        int localX = SectionPos.sectionRelative(x);
        int localZ = SectionPos.sectionRelative(z);

        for (int scanY = y - 1, topY = chunk.getTopFilledSegment()
            + SectionPos.SECTION_MAX_INDEX; scanY <= topY; scanY++) {
            if (this.isOpaque(chunk.getBlockState(localX, scanY, localZ))) {
                return true;
            }
        }

        return false;
    }
}
