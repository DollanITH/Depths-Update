package sayys.ccapi.api.density;

import java.util.Arrays;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.biome.ChunkTerrain;
import sayys.ccapi.api.height.SectionPos;

/**
 * The state of sampling one chunk: its terrain and the corner grids of interpolated subtrees.
 *
 * <p>One thread reuses a context chunk after chunk; {@link #unbounded()} samples single positions without a chunk.</p>
 */
public final class SamplerContext {
    private static final int CUBE_CORNERS = 8;

    private static final float DEFAULT_SURFACE_Y = 63.0F;

    private final float defaultSurfaceY;
    private @Nullable ChunkTerrain terrain;
    private boolean bounded;
    private int minX;
    private int minZ;
    private int minY;
    private int height;
    private Grid[] grids = new Grid[0];
    private int[] cacheX = new int[0];
    private int[] cacheY = new int[0];
    private int[] cacheZ = new int[0];
    private float[] cacheValues = new float[0];
    private boolean[] cacheValid = new boolean[0];

    private SamplerContext(float defaultSurfaceY) {
        this.defaultSurfaceY = defaultSurfaceY;
    }

    /**
     * Creates a context for generating chunks.
     *
     * @param defaultSurfaceY the surface assumed outside the chunk being sampled, typically the sea level
     */
    public static SamplerContext forChunks(float defaultSurfaceY) {
        return new SamplerContext(defaultSurfaceY);
    }

    /**
     * Creates a context sampling positions without a chunk: interpolated subtrees are interpolated between corners
     * sampled on demand, and the surface is the sea level of vanilla's Overworld.
     */
    public static SamplerContext unbounded() {
        return new SamplerContext(DEFAULT_SURFACE_Y);
    }

    /** Starts sampling a chunk, dropping the corner grids of the previous one. */
    public void begin(ChunkTerrain terrain) {
        this.terrain = terrain;
        this.bounded = true;
        this.minX = SectionPos.sectionToBlockCoord(terrain.chunkX());
        this.minZ = SectionPos.sectionToBlockCoord(terrain.chunkZ());
        this.minY = terrain.minY();
        this.height = terrain.height();

        for (Grid grid : this.grids) {
            if (grid != null) {
                grid.clear();
            }
        }

        Arrays.fill(this.cacheValid, false);
    }

    /**
     * Returns the surface of a column: the first Y above its topmost block that blocks motion, from the chunk's
     * terrain inside the chunk being sampled, the default surface elsewhere.
     *
     * @param x the block X coordinate
     * @param z the block Z coordinate
     */
    public float surfaceY(int x, int z) {
        ChunkTerrain current = this.terrain;

        if (current != null && x >> 4 == current.chunkX() && z >> 4 == current.chunkZ()) {
            return current.surfaceY(SectionPos.sectionRelative(x), SectionPos.sectionRelative(z));
        }

        return this.defaultSurfaceY;
    }

    /** Samples a cached subtree: computed once per position until another position is asked for. */
    float cached(int slot, DensitySampler input, int x, int y, int z) {
        if (slot >= this.cacheValid.length) {
            int size = slot + 1;
            this.cacheX = Arrays.copyOf(this.cacheX, size);
            this.cacheY = Arrays.copyOf(this.cacheY, size);
            this.cacheZ = Arrays.copyOf(this.cacheZ, size);
            this.cacheValues = Arrays.copyOf(this.cacheValues, size);
            this.cacheValid = Arrays.copyOf(this.cacheValid, size);
        }

        if (!this.cacheValid[slot] || this.cacheX[slot] != x || this.cacheY[slot] != y || this.cacheZ[slot] != z) {
            this.cacheValues[slot] = input.sample(this, x, y, z);
            this.cacheX[slot] = x;
            this.cacheY[slot] = y;
            this.cacheZ[slot] = z;
            this.cacheValid[slot] = true;
        }

        return this.cacheValues[slot];
    }

    /**
     * Samples an interpolated subtree: inside the chunk being sampled from its cached corner grid, elsewhere between
     * corners sampled on demand.
     */
    float interpolate(int slot, DensitySampler input, int cellXz, int cellY, int x, int y, int z) {
        // Horizontal cells divide 16 and are powers of two; vertical ones usually are.
        int xInCell = x & cellXz - 1;
        int yInCell = (cellY & cellY - 1) == 0 ? y & cellY - 1 : Math.floorMod(y, cellY);
        int zInCell = z & cellXz - 1;

        int cornerX = x - xInCell;
        int cornerY = y - yInCell;
        int cornerZ = z - zInCell;
        float fx = xInCell / (float) cellXz;
        float fy = yInCell / (float) cellY;
        float fz = zInCell / (float) cellXz;

        if (!this.bounded
            || x < this.minX
            || x >= this.minX + SectionPos.SECTION_SIZE
            || z < this.minZ
            || z >= this.minZ + SectionPos.SECTION_SIZE
            || y < this.minY
            || y >= this.minY + this.height) {
            if (xInCell == 0 && yInCell == 0 && zInCell == 0) {
                return input.sample(this, x, y, z);
            }

            return lerp3(
                fx,
                fy,
                fz,
                input.sample(this, cornerX, cornerY, cornerZ),
                input.sample(this, cornerX + cellXz, cornerY, cornerZ),
                input.sample(this, cornerX, cornerY + cellY, cornerZ),
                input.sample(this, cornerX + cellXz, cornerY + cellY, cornerZ),
                input.sample(this, cornerX, cornerY, cornerZ + cellXz),
                input.sample(this, cornerX + cellXz, cornerY, cornerZ + cellXz),
                input.sample(this, cornerX, cornerY + cellY, cornerZ + cellXz),
                input.sample(this, cornerX + cellXz, cornerY + cellY, cornerZ + cellXz)
            );
        }

        Grid grid = this.grid(slot, cellXz, cellY);
        float[] corners = grid.corners;

        if (!grid.hasCell || cornerX != grid.cellX || cornerY != grid.cellYCoord || cornerZ != grid.cellZ) {
            int gridX = (cornerX - this.minX) / cellXz;
            int gridY = Math.floorDiv(cornerY - grid.originY, cellY);
            int gridZ = (cornerZ - this.minZ) / cellXz;

            // Corner bits: X first, then Y, then Z.
            for (int corner = 0; corner < CUBE_CORNERS; corner++) {
                corners[corner] = grid.get(
                    this,
                    input,
                    gridX + (corner & 1),
                    gridY + (corner >> 1 & 1),
                    gridZ + (corner >> 2 & 1)
                );
            }

            grid.cellX = cornerX;
            grid.cellYCoord = cornerY;
            grid.cellZ = cornerZ;
            grid.hasCell = true;
            grid.xLerpsInCell = -1;
        }

        // The blocks of a column in one cell share the lerps along X. Same operations and order as lerp3.
        float[] xLerps = grid.xLerps;

        if (grid.xLerpsInCell != xInCell) {
            xLerps[0] = lerp(fx, corners[0], corners[1]);
            xLerps[1] = lerp(fx, corners[2], corners[3]);
            xLerps[2] = lerp(fx, corners[4], corners[5]);
            xLerps[3] = lerp(fx, corners[6], corners[7]);
            grid.xLerpsInCell = xInCell;
        }

        return lerp(fz, lerp(fy, xLerps[0], xLerps[1]), lerp(fy, xLerps[2], xLerps[3]));
    }

    private Grid grid(int slot, int cellXz, int cellY) {
        if (slot >= this.grids.length) {
            this.grids = Arrays.copyOf(this.grids, slot + 1);
        }

        Grid grid = this.grids[slot];

        if (grid != null && grid.checked && grid.cellXz == cellXz && grid.cellY == cellY) {
            return grid;
        }

        int originY = Math.floorDiv(this.minY, cellY) * cellY;

        if (grid == null
            || grid.cellXz != cellXz
            || grid.cellY != cellY
            || grid.originY != originY
            || grid.sizeY < (this.minY + this.height - originY) / cellY + 2) {
            grid = new Grid(cellXz, cellY, originY, (this.minY + this.height - originY) / cellY + 2);
            this.grids[slot] = grid;
        }

        grid.checked = true;

        return grid;
    }

    /** As modern vanilla's {@code Mth#lerp3}. */
    private static float lerp3(
        float fx,
        float fy,
        float fz,
        float v000,
        float v100,
        float v010,
        float v110,
        float v001,
        float v101,
        float v011,
        float v111
    ) {
        return lerp(
            fz,
            lerp(fy, lerp(fx, v000, v100), lerp(fx, v010, v110)),
            lerp(fy, lerp(fx, v001, v101), lerp(fx, v011, v111))
        );
    }

    private static float lerp(float alpha, float from, float to) {
        return from + alpha * (to - from);
    }

    /** The corners of one interpolated subtree in the chunk being sampled, filled on first use. */
    private static final class Grid {
        private final int cellXz;
        private final int cellY;
        private final int originY;
        private final int sizeXz;
        private final int sizeY;
        private final float[] values;
        private final boolean[] filled;
        private final float[] corners = new float[CUBE_CORNERS];
        private final float[] xLerps = new float[CUBE_CORNERS / 2];
        private boolean checked;
        private boolean hasCell;
        private int cellX;
        private int cellYCoord;
        private int cellZ;
        private int xLerpsInCell = -1;

        Grid(int cellXz, int cellY, int originY, int sizeY) {
            this.cellXz = cellXz;
            this.cellY = cellY;
            this.originY = originY;
            this.sizeXz = SectionPos.SECTION_SIZE / cellXz + 1;
            this.sizeY = sizeY;
            this.values = new float[this.sizeXz * this.sizeXz * sizeY];
            this.filled = new boolean[this.values.length];
        }

        void clear() {
            Arrays.fill(this.filled, false);
            this.checked = false;
            this.hasCell = false;
            this.xLerpsInCell = -1;
        }

        float get(SamplerContext context, DensitySampler input, int gx, int gy, int gz) {
            int index = (gy * this.sizeXz + gz) * this.sizeXz + gx;

            if (!this.filled[index]) {
                this.values[index] = input.sample(
                    context,
                    context.minX + gx * this.cellXz,
                    this.originY + gy * this.cellY,
                    context.minZ + gz * this.cellXz
                );
                this.filled[index] = true;
            }

            return this.values[index];
        }
    }
}
