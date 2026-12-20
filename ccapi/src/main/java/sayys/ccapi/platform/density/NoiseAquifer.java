package sayys.ccapi.platform.density;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.density.DensitySampler;
import sayys.ccapi.api.density.SamplerContext;
import sayys.ccapi.api.height.QuartPos;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.underground.UndergroundSettings;

/**
 * The aquifer of one chunk, a port of modern vanilla's {@code Aquifer.NoiseBasedAquifer}: aquifer centres placed at
 * random in a grid of 16x12x16 blocks, each with a fluid level and type from the floodedness, spread and lava noises,
 * and barriers of rock where neighbouring aquifers of different levels meet.
 *
 * <p>The global fluid, which aquifers near the surface take, is the cave fluid below the dimension's lava level and
 * water below its sea level, as vanilla's lava below {@code y = -54} and water below the sea.</p>
 */
final class NoiseAquifer {
    private static final int X_RANGE = 10;
    private static final int Y_RANGE = 9;
    private static final int Z_RANGE = 10;
    private static final int Y_SPACING = 12;
    private static final int X_SPACING_SHIFT = 4;
    private static final int Z_SPACING_SHIFT = 4;
    private static final int SAMPLE_OFFSET_X = -5;
    private static final int SAMPLE_OFFSET_Y = 1;
    private static final int SAMPLE_OFFSET_Z = -5;
    private static final int MIN_CELL_SAMPLE_X = 0;
    private static final int MIN_CELL_SAMPLE_Y = -1;
    private static final int MIN_CELL_SAMPLE_Z = 0;
    private static final int MAX_CELL_SAMPLE_X = 1;
    private static final int MAX_CELL_SAMPLE_Y = 1;
    private static final int MAX_CELL_SAMPLE_Z = 1;
    /** The squared distance over which two aquifer centres stop being similar. */
    private static final double SIMILARITY_DISTANCE = 25.0;
    private static final int FLOWING_UPDATE_NEAREST_DISTANCE = 10;
    private static final int FLOWING_UPDATE_SECOND_DISTANCE = 12;
    private static final double FLOWING_UPDATE_SIMILARITY = similarity(
        FLOWING_UPDATE_NEAREST_DISTANCE * FLOWING_UPDATE_NEAREST_DISTANCE,
        FLOWING_UPDATE_SECOND_DISTANCE * FLOWING_UPDATE_SECOND_DISTANCE
    );
    /** The blocks above the estimated surface that still count as below it. */
    private static final int SURFACE_MARGIN = 8;

    private static final double LAVA_WATER_PRESSURE = 2.0;
    private static final double PRESSURE_SCALE = 2.0;
    private static final double ABOVE_MIDDLE_GRADIENT_DIVISOR = 1.5;
    private static final double ABOVE_OUTSIDE_GRADIENT_DIVISOR = 2.5;
    private static final double BELOW_GRADIENT_OFFSET = 3.0;
    private static final double BELOW_MIDDLE_GRADIENT_DIVISOR = 3.0;
    private static final double BELOW_OUTSIDE_GRADIENT_DIVISOR = 10.0;
    /** The gradients within this distance of zero mix in the barrier noise. */
    private static final double BARRIER_GRADIENT_RANGE = 2.0;

    private static final double NOT_FLOODED = -1.0;
    private static final double FLOODEDNESS_DEPTH = 64.0;
    private static final double FULLY_FLOODED_THRESHOLD_MIN = -0.3;
    private static final double FULLY_FLOODED_THRESHOLD_MAX = 0.8;
    private static final double PARTIALLY_FLOODED_THRESHOLD_MIN = -0.8;
    private static final double PARTIALLY_FLOODED_THRESHOLD_MAX = 0.4;
    private static final int FLUID_LEVEL_CELL_WIDTH = 16;
    private static final int FLUID_LEVEL_CELL_HEIGHT = 40;
    private static final float FLUID_LEVEL_SPREAD_SCALE = 10.0F;
    private static final int FLUID_LEVEL_STEP = 3;
    private static final int LAVA_AQUIFER_MAX_LEVEL = -10;
    private static final int FLUID_TYPE_CELL_WIDTH = 64;
    private static final int FLUID_TYPE_CELL_HEIGHT = 40;
    private static final double LAVA_NOISE_THRESHOLD = 0.3;
    private static final int[][] SURFACE_SAMPLING_OFFSETS_IN_CHUNKS = {
        {0, 0},
        {-2, -1},
        {-1, -1},
        {0, -1},
        {1, -1},
        {-3, 0},
        {-2, 0},
        {-1, 0},
        {1, 0},
        {-2, 1},
        {-1, 1},
        {0, 1},
        {1, 1}};
    /** Modern vanilla's {@code DimensionType.WAY_BELOW_MIN_Y}, the level of a dry aquifer. */
    private static final int WAY_BELOW_MIN_Y = -32512;

    private final Samplers samplers;
    private final SamplerContext context;
    private final PositionalRandomFactory random;
    private final UndergroundSettings underground;
    private final IBlockState water;
    private final FluidStatus[] statusCache;
    private final int[] locationX;
    private final int[] locationY;
    private final int[] locationZ;
    private final boolean[] located;
    private final int minGridX;
    private final int minGridY;
    private final int minGridZ;
    private final int gridSizeX;
    private final int gridSizeZ;
    private final int skipSamplingAboveY;
    private boolean shouldScheduleFluidUpdate;

    NoiseAquifer(
        Samplers samplers,
        SamplerContext context,
        PositionalRandomFactory random,
        UndergroundSettings underground,
        int minBlockX,
        int minBlockY,
        int minBlockZ,
        int maxBlockX,
        int maxBlockY,
        int maxBlockZ
    ) {
        this.samplers = samplers;
        this.context = context;
        this.random = random;
        this.underground = underground;
        this.water = Blocks.WATER.getDefaultState();
        this.minGridX = gridX(minBlockX + SAMPLE_OFFSET_X) + MIN_CELL_SAMPLE_X;
        int maxGridX = gridX(maxBlockX + SAMPLE_OFFSET_X) + MAX_CELL_SAMPLE_X;
        this.gridSizeX = maxGridX - this.minGridX + 1;
        this.minGridY = gridY(minBlockY + SAMPLE_OFFSET_Y) + MIN_CELL_SAMPLE_Y;
        int maxGridY = gridY(maxBlockY + SAMPLE_OFFSET_Y) + MAX_CELL_SAMPLE_Y;
        int gridSizeY = maxGridY - this.minGridY + 1;
        this.minGridZ = gridZ(minBlockZ + SAMPLE_OFFSET_Z) + MIN_CELL_SAMPLE_Z;
        int maxGridZ = gridZ(maxBlockZ + SAMPLE_OFFSET_Z) + MAX_CELL_SAMPLE_Z;
        this.gridSizeZ = maxGridZ - this.minGridZ + 1;
        int size = this.gridSizeX * gridSizeY * this.gridSizeZ;
        this.statusCache = new FluidStatus[size];
        this.locationX = new int[size];
        this.locationY = new int[size];
        this.locationZ = new int[size];
        this.located = new boolean[size];
        // Above the highest surface the aquifer can reach, modern vanilla takes the global fluid at once.
        int maxAdjustedSurface = this.maxSurfaceLevel(
            fromGridX(this.minGridX, 0),
            fromGridZ(this.minGridZ, 0),
            fromGridX(maxGridX, X_RANGE - 1),
            fromGridZ(maxGridZ, Z_RANGE - 1)
        ) + SURFACE_MARGIN;
        this.skipSamplingAboveY = fromGridY(gridY(maxAdjustedSurface + Y_SPACING) + 1, Y_SPACING - 1) - 1;
    }

    /** The highest estimated surface over an area, sampled on the quart grid, as {@code maxSurfaceLevel}. */
    private int maxSurfaceLevel(int minX, int minZ, int maxX, int maxZ) {
        int max = Integer.MIN_VALUE;

        for (int x = quantized(minX); x <= maxX; x += QuartPos.SECTION_SIZE) {
            for (int z = quantized(minZ); z <= maxZ; z += QuartPos.SECTION_SIZE) {
                max = Math.max(max, this.surfaceLevel(x, z));
            }
        }

        return max;
    }

    /**
     * Decides a carved block, as {@code computeSubstance}.
     *
     * @return the fluid or air to place, or {@code null} to keep the block as rock
     */
    @Nullable
    IBlockState computeSubstance(int x, int y, int z, double density) {
        this.shouldScheduleFluidUpdate = false;

        if (density > 0.0) {
            return null;
        }

        FluidStatus global = this.globalFluid(y);

        if (y > this.skipSamplingAboveY || isLava(global.at(y))) {
            return global.at(y);
        }

        int xAnchor = gridX(x + SAMPLE_OFFSET_X);
        int yAnchor = gridY(y + SAMPLE_OFFSET_Y);
        int zAnchor = gridZ(z + SAMPLE_OFFSET_Z);
        int distance1 = Integer.MAX_VALUE;
        int distance2 = Integer.MAX_VALUE;
        int distance3 = Integer.MAX_VALUE;
        int distance4 = Integer.MAX_VALUE;
        int closest1 = 0;
        int closest2 = 0;
        int closest3 = 0;
        int closest4 = 0;

        for (int cellX = MIN_CELL_SAMPLE_X; cellX <= MAX_CELL_SAMPLE_X; cellX++) {
            for (int cellY = MIN_CELL_SAMPLE_Y; cellY <= MAX_CELL_SAMPLE_Y; cellY++) {
                for (int cellZ = MIN_CELL_SAMPLE_Z; cellZ <= MAX_CELL_SAMPLE_Z; cellZ++) {
                    int index = this.locate(xAnchor + cellX, yAnchor + cellY, zAnchor + cellZ);
                    int dx = this.locationX[index] - x;
                    int dy = this.locationY[index] - y;
                    int dz = this.locationZ[index] - z;
                    int distance = dx * dx + dy * dy + dz * dz;

                    if (distance1 >= distance) {
                        closest4 = closest3;
                        closest3 = closest2;
                        closest2 = closest1;
                        closest1 = index;
                        distance4 = distance3;
                        distance3 = distance2;
                        distance2 = distance1;
                        distance1 = distance;
                    } else if (distance2 >= distance) {
                        closest4 = closest3;
                        closest3 = closest2;
                        closest2 = index;
                        distance4 = distance3;
                        distance3 = distance2;
                        distance2 = distance;
                    } else if (distance3 >= distance) {
                        closest4 = closest3;
                        closest3 = index;
                        distance4 = distance3;
                        distance3 = distance;
                    } else if (distance4 >= distance) {
                        closest4 = index;
                        distance4 = distance;
                    }
                }
            }
        }

        FluidStatus status1 = this.status(closest1);
        double similarity12 = similarity(distance1, distance2);
        IBlockState fluid = status1.at(y);

        if (similarity12 <= 0.0) {
            this.shouldScheduleFluidUpdate = similarity12 >= FLOWING_UPDATE_SIMILARITY
                && !status1.equals(this.status(closest2));

            return fluid;
        }

        if (fluid.getMaterial() == Material.WATER && isLava(this.globalFluid(y - 1).at(y - 1))) {
            this.shouldScheduleFluidUpdate = true;

            return fluid;
        }

        double[] barrierNoise = {Double.NaN};
        FluidStatus status2 = this.status(closest2);

        if (density + similarity12 * this.pressure(x, y, z, barrierNoise, status1, status2) > 0.0) {
            return null;
        }

        FluidStatus status3 = this.status(closest3);
        double similarity13 = similarity(distance1, distance3);

        if (similarity13 > 0.0
            && density + similarity12 * similarity13 * this.pressure(x, y, z, barrierNoise, status1, status3) > 0.0) {
            return null;
        }

        double similarity23 = similarity(distance2, distance3);

        if (similarity23 > 0.0
            && density + similarity12 * similarity23 * this.pressure(x, y, z, barrierNoise, status2, status3) > 0.0) {
            return null;
        }

        boolean mayFlow12 = !status1.equals(status2);
        boolean mayFlow23 = similarity23 >= FLOWING_UPDATE_SIMILARITY && !status2.equals(status3);
        boolean mayFlow13 = similarity13 >= FLOWING_UPDATE_SIMILARITY && !status1.equals(status3);
        this.shouldScheduleFluidUpdate = mayFlow12
            || mayFlow23
            || mayFlow13
            || similarity13 >= FLOWING_UPDATE_SIMILARITY
                && similarity(distance1, distance4) >= FLOWING_UPDATE_SIMILARITY
                && !status1.equals(this.status(closest4));

        return fluid;
    }

    /**
     * Whether the fluid the last decision placed may flow, as modern vanilla's {@code shouldScheduleFluidUpdate}: it
     * lies where aquifers of different levels or fluids meet, so it needs a fluid tick.
     *
     * @return {@code true} if it may flow
     */
    boolean shouldScheduleFluidUpdate() {
        return this.shouldScheduleFluidUpdate;
    }

    private int locate(int gridX, int gridY, int gridZ) {
        int index = ((gridY - this.minGridY) * this.gridSizeZ + gridZ - this.minGridZ) * this.gridSizeX + gridX
            - this.minGridX;

        if (!this.located[index]) {
            RandomSource cell = this.random.at(gridX, gridY, gridZ);
            this.locationX[index] = fromGridX(gridX, cell.nextInt(X_RANGE));
            this.locationY[index] = fromGridY(gridY, cell.nextInt(Y_RANGE));
            this.locationZ[index] = fromGridZ(gridZ, cell.nextInt(Z_RANGE));
            this.located[index] = true;
        }

        return index;
    }

    private FluidStatus status(int index) {
        FluidStatus status = this.statusCache[index];

        if (status == null) {
            status = this.computeFluid(this.locationX[index], this.locationY[index], this.locationZ[index]);
            this.statusCache[index] = status;
        }

        return status;
    }

    private static double similarity(int distance1, int distance2) {
        return 1.0 - (distance2 - distance1) / SIMILARITY_DISTANCE;
    }

    private double pressure(int x, int y, int z, double[] barrierNoise, FluidStatus status1, FluidStatus status2) {
        IBlockState type1 = status1.at(y);
        IBlockState type2 = status2.at(y);

        if (isLava(type1) && type2.getMaterial() == Material.WATER
            || type1.getMaterial() == Material.WATER && isLava(type2)) {
            return LAVA_WATER_PRESSURE;
        }

        int fluidYDiff = Math.abs(status1.level() - status2.level());

        if (fluidYDiff == 0) {
            return 0.0;
        }

        double averageFluidY = 0.5 * (status1.level() + status2.level());
        double aboveAverage = y + 0.5 - averageFluidY;
        double towardsMiddle = fluidYDiff / 2.0 - Math.abs(aboveAverage);
        double gradient;

        if (aboveAverage > 0.0) {
            gradient = towardsMiddle > 0.0
                ? towardsMiddle / ABOVE_MIDDLE_GRADIENT_DIVISOR
                : towardsMiddle / ABOVE_OUTSIDE_GRADIENT_DIVISOR;
        } else {
            double centerPoint = BELOW_GRADIENT_OFFSET + towardsMiddle;
            gradient = centerPoint > 0.0
                ? centerPoint / BELOW_MIDDLE_GRADIENT_DIVISOR
                : centerPoint / BELOW_OUTSIDE_GRADIENT_DIVISOR;
        }

        double noise = 0.0;

        if (gradient >= -BARRIER_GRADIENT_RANGE && gradient <= BARRIER_GRADIENT_RANGE) {
            if (Double.isNaN(barrierNoise[0])) {
                barrierNoise[0] = this.samplers.barrier().sample(this.context, x, y, z);
            }

            noise = barrierNoise[0];
        }

        return PRESSURE_SCALE * (noise + gradient);
    }

    private FluidStatus computeFluid(int x, int y, int z) {
        FluidStatus global = this.globalFluid(y);
        int lowestSurface = Integer.MAX_VALUE;
        int topOfCell = y + Y_SPACING;
        int bottomOfCell = y - Y_SPACING;
        boolean centerUnderGlobalFluid = false;

        for (int[] offset : SURFACE_SAMPLING_OFFSETS_IN_CHUNKS) {
            int sampleX = x + SectionPos.sectionToBlockCoord(offset[0]);
            int sampleZ = z + SectionPos.sectionToBlockCoord(offset[1]);
            int surface = this.surfaceLevel(sampleX, sampleZ);
            int adjusted = surface + SURFACE_MARGIN;
            boolean start = offset[0] == 0 && offset[1] == 0;

            if (start && bottomOfCell > adjusted) {
                return global;
            }

            boolean pokesAboveSurface = topOfCell > adjusted;

            if (pokesAboveSurface || start) {
                FluidStatus atSurface = this.globalFluid(adjusted);

                if (atSurface.at(adjusted).getMaterial() != Material.AIR) {
                    if (start) {
                        centerUnderGlobalFluid = true;
                    }

                    if (pokesAboveSurface) {
                        return atSurface;
                    }
                }
            }

            lowestSurface = Math.min(lowestSurface, surface);
        }

        int level = this.computeSurfaceLevel(x, y, z, global, lowestSurface, centerUnderGlobalFluid);

        return new FluidStatus(level, this.computeFluidType(x, y, z, global, level));
    }

    private int surfaceLevel(int x, int z) {
        return (int) Math.floor(this.samplers.surfaceLevel().sample(this.context, quantized(x), 0, quantized(z)));
    }

    /** Rounds a block coordinate down to its quart's first block. */
    private static int quantized(int blockCoord) {
        return QuartPos.toBlock(QuartPos.fromBlock(blockCoord));
    }

    private int computeSurfaceLevel(
        int x,
        int y,
        int z,
        FluidStatus global,
        int lowestSurface,
        boolean centerUnderGlobalFluid
    ) {
        double partiallyFlooded;
        double fullyFlooded;
        DensitySampler exclusion = this.samplers.exclusion();

        if (exclusion != null && exclusion.sample(this.context, x, y, z) > 0.0F) {
            partiallyFlooded = NOT_FLOODED;
            fullyFlooded = NOT_FLOODED;
        } else {
            int distanceBelowSurface = lowestSurface + SURFACE_MARGIN - y;
            double factor = centerUnderGlobalFluid
                ? clampedMap(distanceBelowSurface, 0.0, FLOODEDNESS_DEPTH, 1.0, 0.0)
                : 0.0;
            double floodedness = Math.clamp(
                this.samplers.fluidLevelFloodedness().sample(this.context, x, y, z),
                -1.0,
                1.0
            );
            double fullyThreshold = map(factor, 1.0, 0.0, FULLY_FLOODED_THRESHOLD_MIN, FULLY_FLOODED_THRESHOLD_MAX);
            double partiallyThreshold = map(
                factor,
                1.0,
                0.0,
                PARTIALLY_FLOODED_THRESHOLD_MIN,
                PARTIALLY_FLOODED_THRESHOLD_MAX
            );
            partiallyFlooded = floodedness - partiallyThreshold;
            fullyFlooded = floodedness - fullyThreshold;
        }

        if (fullyFlooded > 0.0) {
            return global.level();
        }

        if (partiallyFlooded > 0.0) {
            int cellX = Math.floorDiv(x, FLUID_LEVEL_CELL_WIDTH);
            int cellY = Math.floorDiv(y, FLUID_LEVEL_CELL_HEIGHT);
            int cellZ = Math.floorDiv(z, FLUID_LEVEL_CELL_WIDTH);
            double spread = this.samplers.fluidLevelSpread().sample(this.context, cellX, cellY, cellZ)
                * FLUID_LEVEL_SPREAD_SCALE;
            int quantized = (int) Math.floor(spread / FLUID_LEVEL_STEP) * FLUID_LEVEL_STEP;

            return Math.min(lowestSurface, cellY * FLUID_LEVEL_CELL_HEIGHT + FLUID_LEVEL_CELL_HEIGHT / 2 + quantized);
        }

        return WAY_BELOW_MIN_Y;
    }

    private IBlockState computeFluidType(int x, int y, int z, FluidStatus global, int level) {
        IBlockState type = global.type();

        if (level <= LAVA_AQUIFER_MAX_LEVEL && level != WAY_BELOW_MIN_Y && !isLava(global.type())) {
            double lava = this.samplers.lava()
                .sample(
                    this.context,
                    Math.floorDiv(x, FLUID_TYPE_CELL_WIDTH),
                    Math.floorDiv(y, FLUID_TYPE_CELL_HEIGHT),
                    Math.floorDiv(z, FLUID_TYPE_CELL_WIDTH)
                );

            if (Math.abs(lava) > LAVA_NOISE_THRESHOLD) {
                type = this.underground.caveFluidOr(Blocks.LAVA.getDefaultState(), y);
            }
        }

        return type;
    }

    /** The cave fluid below the lava level, water below the sea level. */
    private FluidStatus globalFluid(int y) {
        int lavaLevel = this.underground.lavaLevel();

        return y < lavaLevel
            ? new FluidStatus(lavaLevel, this.underground.caveFluidOr(Blocks.LAVA.getDefaultState(), y))
            : new FluidStatus(this.underground.seaLevel(), this.water);
    }

    private static boolean isLava(IBlockState state) {
        return state.getMaterial() == Material.LAVA;
    }

    private static double map(double value, double fromMin, double fromMax, double toMin, double toMax) {
        return toMin + (value - fromMin) / (fromMax - fromMin) * (toMax - toMin);
    }

    private static double clampedMap(double value, double fromMin, double fromMax, double toMin, double toMax) {
        double factor = (value - fromMin) / (fromMax - fromMin);

        return factor < 0.0 ? toMin : factor > 1.0 ? toMax : toMin + factor * (toMax - toMin);
    }

    private static int gridX(int blockCoord) {
        return blockCoord >> X_SPACING_SHIFT;
    }

    private static int fromGridX(int gridCoord, int offset) {
        return (gridCoord << X_SPACING_SHIFT) + offset;
    }

    private static int gridY(int blockCoord) {
        return Math.floorDiv(blockCoord, Y_SPACING);
    }

    private static int fromGridY(int gridCoord, int offset) {
        return gridCoord * Y_SPACING + offset;
    }

    private static int gridZ(int blockCoord) {
        return blockCoord >> Z_SPACING_SHIFT;
    }

    private static int fromGridZ(int gridCoord, int offset) {
        return (gridCoord << Z_SPACING_SHIFT) + offset;
    }

    /** A fluid level and the fluid below it. */
    private record FluidStatus(int level, IBlockState type) {
        IBlockState at(int y) {
            return y < this.level ? this.type : Blocks.AIR.getDefaultState();
        }
    }

    /** The compiled inputs of an aquifer. */
    record Samplers(
        DensitySampler barrier,
        DensitySampler fluidLevelFloodedness,
        DensitySampler fluidLevelSpread,
        DensitySampler lava,
        @Nullable DensitySampler exclusion,
        DensitySampler surfaceLevel
    ) {}
}
