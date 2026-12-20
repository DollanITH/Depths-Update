package sayys.ccapi.platform.biome;

import java.util.Arrays;

import net.minecraft.world.chunk.Chunk;

import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.Heightmap;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.core.HeightContext;

/** The terrain of a generated chunk, with column surfaces scanned once on first use. */
final class ChunkTerrainView implements ChunkTerrain {
    private static final int UNSCANNED = Integer.MIN_VALUE;

    private final Chunk chunk;
    private final HeightContext height;
    private final int[] surfaces = new int[ChunkColumns.COUNT];

    ChunkTerrainView(Chunk chunk, HeightContext height) {
        this.chunk = chunk;
        this.height = height;
        Arrays.fill(this.surfaces, UNSCANNED);
    }

    @Override
    public int chunkX() {
        return this.chunk.x;
    }

    @Override
    public int chunkZ() {
        return this.chunk.z;
    }

    @Override
    public int minY() {
        return this.height.minY();
    }

    @Override
    public int height() {
        return this.height.height();
    }

    @Override
    public int surfaceY(int localX, int localZ) {
        int index = ChunkColumns.ofBlock(localX, localZ);
        int surface = this.surfaces[index];

        if (surface == UNSCANNED) {
            surface = this.scan(SectionPos.sectionRelative(localX), SectionPos.sectionRelative(localZ));
            this.surfaces[index] = surface;
        }

        return surface;
    }

    private int scan(int localX, int localZ) {
        int minY = this.height.minY();

        for (int y = Math.min(
            this.chunk.getTopFilledSegment() + SectionPos.SECTION_MAX_INDEX,
            minY + this.height.height() - 1
        ); y >= minY; y--) {
            if (Heightmap.OCEAN_FLOOR.isOpaque(this.chunk.getBlockState(localX, y, localZ))) {
                return y + 1;
            }
        }

        return minY;
    }
}
