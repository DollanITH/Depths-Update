package sayys.ccapi.platform.density;

import net.minecraft.world.chunk.ChunkPrimer;

import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.generation.PrimerContext;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.placement.Heightmap;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.platform.generation.PrimerTop;

/** The terrain of a chunk in a primer, with column surfaces scanned once before carving starts. */
final class PrimerTerrain implements ChunkTerrain {
    private final PrimerContext context;
    private final int[] surfaces = new int[ChunkColumns.COUNT];
    private final int highestSurface;

    PrimerTerrain(PrimerContext context, ChunkPrimer primer) {
        this.context = context;

        int minY = context.height().minY();
        int top = PrimerTop.scanStart(primer, context.height().maxY());
        int highest = minY;

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                int surface = minY;

                for (int y = top; y >= minY; y--) {
                    if (Heightmap.OCEAN_FLOOR.isOpaque(primer.getBlockState(x, y, z))) {
                        surface = y + 1;
                        break;
                    }
                }

                this.surfaces[ChunkColumns.index(x, z)] = surface;
                highest = Math.max(highest, surface);
            }
        }

        this.highestSurface = highest;
    }

    int highestSurface() {
        return this.highestSurface;
    }

    @Override
    public int chunkX() {
        return this.context.chunkX();
    }

    @Override
    public int chunkZ() {
        return this.context.chunkZ();
    }

    @Override
    public int minY() {
        return this.context.height().minY();
    }

    @Override
    public int height() {
        return this.context.height().height();
    }

    @Override
    public int surfaceY(int localX, int localZ) {
        return this.surfaces[ChunkColumns.ofBlock(localX, localZ)];
    }
}
