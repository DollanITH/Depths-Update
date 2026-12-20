package sayys.ccapi.platform.density;

import java.util.BitSet;

import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.core.ChunkColumns;

/**
 * The blocks material rules placed in the chunk being generated on this thread. Carvers cut them as they cut the
 * stone they replaced, so ore veins never float in caves: modern vanilla decides materials only where its terrain is
 * solid, and its carvers cut through them.
 */
public final class MaterialPlacements {
    private static final ThreadLocal<MaterialPlacements> CURRENT = new ThreadLocal<>();

    private final World world;
    private final int chunkX;
    private final int chunkZ;
    private final int minY;
    private final int height;
    private final BitSet placed;

    private MaterialPlacements(World world, int chunkX, int chunkZ, int minY, int height) {
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.minY = minY;
        this.height = height;
        this.placed = new BitSet(height * ChunkColumns.COUNT);
    }

    /** Starts recording the placements of a chunk on this thread. */
    static MaterialPlacements start(World world, int chunkX, int chunkZ, int minY, int maxY) {
        MaterialPlacements placements = new MaterialPlacements(world, chunkX, chunkZ, minY, maxY - minY + 1);
        CURRENT.set(placements);

        return placements;
    }

    /** Drops the placements recorded on this thread. */
    static void end() {
        CURRENT.remove();
    }

    void mark(int x, int y, int z) {
        this.placed.set(this.index(x, y, z));
    }

    private int index(int x, int y, int z) {
        return (y - this.minY) * ChunkColumns.COUNT + ChunkColumns.ofBlock(x, z);
    }

    /**
     * Tests whether a material rule placed a block of the chunk being generated on this thread.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param x the X coordinate inside the chunk
     * @param y the block Y coordinate
     * @param z the Z coordinate inside the chunk
     * @return {@code true} if one did
     */
    public static boolean contains(World world, int chunkX, int chunkZ, int x, int y, int z) {
        MaterialPlacements placements = current(world, chunkX, chunkZ);

        return placements != null
            && y >= placements.minY
            && y < placements.minY + placements.height
            && placements.placed.get(placements.index(x, y, z));
    }

    static @Nullable MaterialPlacements current(World world, int chunkX, int chunkZ) {
        MaterialPlacements placements = CURRENT.get();

        return placements != null
            && placements.world == world
            && placements.chunkX == chunkX
            && placements.chunkZ == chunkZ ? placements : null;
    }
}
