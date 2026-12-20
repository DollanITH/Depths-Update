package sayys.ccapi.api.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.WeakHashMap;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.NormalNoise;
import sayys.ccapi.api.noise.RandomSource;
import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WritableArea;

/**
 * A hollow ball of layered blocks with crystals inside and often a crack in its side, as modern vanilla's
 * {@code GeodeFeature}, for any blocks.
 *
 * <p>A geode that would reach beyond the {@link WritableArea} moves inwards just far enough to stay whole; one that
 * still does not fit is not placed.</p>
 */
public final class GeodeFeature implements Feature {
    static final NormalNoise NOISE = NormalNoise.createParity(-4, 1.0);
    private static final Map<World, Noise> NOISES = new WeakHashMap<>();
    private static final EnumFacing[] DIRECTIONS = EnumFacing.values();
    private static final int FIT_ATTEMPTS = 3;
    /** The geodes with more distribution points than this have larger cracks. */
    private static final int CRACK_ADJUSTMENT_MIN_POINTS = 3;
    private static final int CRACK_DIRECTIONS = 4;
    /** The heights of a crack's three points above the origin. */
    private static final int[] CRACK_HEIGHTS = {7, 5, 1};

    static final byte NONE = 0;
    static final byte FILLING = 1;
    private static final byte CRACK = 2;
    static final byte INNER = 3;
    private static final byte MIDDLE = 4;
    static final byte OUTER = 5;

    private final Materials materials;
    private final Settings settings;

    /**
     * Creates the feature.
     *
     * @param materials the blocks of the geode
     * @param settings its numbers
     */
    public GeodeFeature(Materials materials, Settings settings) {
        this.materials = Objects.requireNonNull(materials, "materials");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Creates the feature with the numbers of modern vanilla's {@code amethyst_geode}.
     *
     * @param materials the blocks of the geode
     */
    public static GeodeFeature of(Materials materials) {
        return new GeodeFeature(materials, Settings.AMETHYST);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();
        Settings settings = this.settings;
        int numPoints = settings.distributionPoints().sample(random);
        double crackSizeAdjustment = (double) numPoints / settings.outerWallDistance().maxInclusive();
        Thresholds thresholds = new Thresholds(
            1.0 / Math.sqrt(settings.layers().filling()),
            1.0 / Math.sqrt(settings.layers().innerLayer() + crackSizeAdjustment),
            1.0 / Math.sqrt(settings.layers().middleLayer() + crackSizeAdjustment),
            1.0 / Math.sqrt(settings.layers().outerLayer() + crackSizeAdjustment),
            1.0 / Math.sqrt(
                settings.crack().baseCrackSize() + random.nextDouble() / 2.0 + (numPoints > CRACK_ADJUSTMENT_MIN_POINTS
                    ? crackSizeAdjustment
                    : 0.0)
            )
        );
        boolean shouldGenerateCrack = random.nextFloat() < settings.crack().generateCrackChance();
        Point[] points = new Point[numPoints];

        for (int index = 0; index < numPoints; index++) {
            int x = settings.outerWallDistance().sample(random);
            int y = settings.outerWallDistance().sample(random);
            int z = settings.outerWallDistance().sample(random);
            points[index] = new Point(x, y, z, settings.pointOffset().sample(random));
        }

        Point[] crackPoints = shouldGenerateCrack
            ? crackPoints(random.nextInt(CRACK_DIRECTIONS), numPoints * 2 + 1)
            : new Point[0];
        Noise noise = noise(world);
        WritableArea area = context.area();
        BlockPos start = origin;
        byte[] layers = null;

        for (int attempt = 0; attempt < FIT_ATTEMPTS; attempt++) {
            layers = this.layers(noise, start, points, crackPoints, shouldGenerateCrack, thresholds);
            BlockPos shift = area == null ? BlockPos.ORIGIN : this.shiftInto(area, start, layers);

            if (shift == null) {
                return false;
            }

            if (shift.equals(BlockPos.ORIGIN)) {
                break;
            }

            start = start.add(shift);
            layers = null;
        }

        if (layers == null || !this.hasFewInvalidPoints(world, start, points)) {
            return false;
        }

        this.placeBlocks(world, random, start, layers);

        return true;
    }

    private static Noise noise(World world) {
        synchronized (NOISES) {
            return NOISES.computeIfAbsent(world, key -> NOISE.create(RandomSource.legacy(key.getSeed())));
        }
    }

    private static Point[] crackPoints(int direction, int crackOffset) {
        int offsetX = direction == 0 || direction == 2 ? crackOffset : 0;
        int offsetZ = direction == 1 || direction == 2 ? crackOffset : 0;
        Point[] points = new Point[CRACK_HEIGHTS.length];

        for (int index = 0; index < points.length; index++) {
            points[index] = new Point(offsetX, CRACK_HEIGHTS[index], offsetZ, 0);
        }

        return points;
    }

    /** The layer of every position of the generation box, as modern vanilla decides it, without placing anything. */
    byte[] layers(
        Noise noise,
        BlockPos origin,
        Point[] points,
        Point[] crackPoints,
        boolean crack,
        Thresholds thresholds
    ) {
        int min = this.settings.minGenOffset();
        int size = this.settings.maxGenOffset() - min + 1;
        byte[] layers = new byte[size * size * size];
        int index = 0;

        // As BlockPos#getAllInBox: X fastest, then Y, then Z.
        for (int dz = 0; dz < size; dz++) {
            for (int dy = 0; dy < size; dy++) {
                for (int dx = 0; dx < size; dx++) {
                    int x = origin.getX() + min + dx;
                    int y = origin.getY() + min + dy;
                    int z = origin.getZ() + min + dz;
                    double noiseOffset = noise.get(x, y, z) * this.settings.noiseMultiplier();
                    double distSumShell = 0.0;

                    for (Point point : points) {
                        distSumShell += invSqrt(distSqr(x, y, z, origin, point) + point.offset()) + noiseOffset;
                    }

                    byte layer = NONE;

                    if (distSumShell >= thresholds.outerCrust()) {
                        if (distSumShell >= thresholds.innerAir()) {
                            layer = FILLING;
                        } else {
                            double distSumCrack = 0.0;

                            for (Point point : crackPoints) {
                                distSumCrack += invSqrt(
                                    distSqr(x, y, z, origin, point) + this.settings.crack().crackPointOffset()
                                ) + noiseOffset;
                            }

                            if (crack && distSumCrack >= thresholds.crackSize()) {
                                layer = CRACK;
                            } else if (distSumShell >= thresholds.innermostBlockLayer()) {
                                layer = INNER;
                            } else if (distSumShell >= thresholds.innerCrust()) {
                                layer = MIDDLE;
                            } else {
                                layer = OUTER;
                            }
                        }
                    }

                    layers[index++] = layer;
                }
            }
        }

        return layers;
    }

    private static double distSqr(int x, int y, int z, BlockPos origin, Point point) {
        double dx = x - (origin.getX() + point.x());
        double dy = y - (origin.getY() + point.y());
        double dz = z - (origin.getZ() + point.z());

        return dx * dx + dy * dy + dz * dz;
    }

    private static double invSqrt(double value) {
        return 1.0 / Math.sqrt(value);
    }

    /**
     * The least move that keeps every block the geode writes, crystals one block beside its inner layer included,
     * inside the area: zero when it fits, {@code null} when it cannot.
     */
    private BlockPos shiftInto(WritableArea area, BlockPos origin, byte[] layers) {
        int min = this.settings.minGenOffset();
        int size = this.settings.maxGenOffset() - min + 1;
        int lowX = Integer.MAX_VALUE;
        int highX = Integer.MIN_VALUE;
        int lowZ = Integer.MAX_VALUE;
        int highZ = Integer.MIN_VALUE;
        int index = 0;

        for (int dz = 0; dz < size; dz++) {
            for (int dy = 0; dy < size; dy++) {
                for (int dx = 0; dx < size; dx++) {
                    byte layer = layers[index++];

                    if (layer != NONE) {
                        int reach = layer == INNER ? 1 : 0;
                        lowX = Math.min(lowX, dx - reach);
                        highX = Math.max(highX, dx + reach);
                        lowZ = Math.min(lowZ, dz - reach);
                        highZ = Math.max(highZ, dz + reach);
                    }
                }
            }
        }

        if (lowX > highX) {
            return BlockPos.ORIGIN;
        }

        int baseX = origin.getX() + min;
        int baseZ = origin.getZ() + min;
        int shiftX = shift(baseX + lowX, baseX + highX, area.minX(), area.maxX());
        int shiftZ = shift(baseZ + lowZ, baseZ + highZ, area.minZ(), area.maxZ());

        if (shiftX == Integer.MIN_VALUE || shiftZ == Integer.MIN_VALUE) {
            return null;
        }

        return new BlockPos(shiftX, 0, shiftZ);
    }

    /** The least move of the span {@code [low, high]} into {@code [min, max]}, or {@code MIN_VALUE} if it is too wide. */
    static int shift(int low, int high, int min, int max) {
        if (high - low > max - min) {
            return Integer.MIN_VALUE;
        }

        if (low < min) {
            return min - low;
        }

        return high > max ? max - high : 0;
    }

    /** As modern vanilla: too many distribution points in air or in invalid blocks, and there is no geode. */
    private boolean hasFewInvalidPoints(World world, BlockPos origin, Point[] points) {
        int invalid = 0;

        for (Point point : points) {
            IBlockState state = world.getBlockState(origin.add(point.x(), point.y(), point.z()));

            if (state.getMaterial() == Material.AIR || this.materials.invalidBlocks().test(state)) {
                invalid++;

                if (invalid > this.settings.invalidBlocksThreshold()) {
                    return false;
                }
            }
        }

        return true;
    }

    private void placeBlocks(World world, Random random, BlockPos origin, byte[] layers) {
        Settings settings = this.settings;
        Materials materials = this.materials;
        int min = settings.minGenOffset();
        int size = settings.maxGenOffset() - min + 1;
        List<BlockPos> potentialCrystalPlacements = new ArrayList<>();
        int index = 0;

        for (int dz = 0; dz < size; dz++) {
            for (int dy = 0; dy < size; dy++) {
                for (int dx = 0; dx < size; dx++) {
                    byte layer = layers[index++];

                    if (layer == NONE) {
                        continue;
                    }

                    BlockPos pos = origin.add(min + dx, min + dy, min + dz);

                    switch (layer) {
                        case FILLING -> this.safeSetBlock(world, pos, materials.filling().getState(random, pos));
                        case CRACK -> this.safeSetBlock(world, pos, Blocks.AIR.getDefaultState());
                        case INNER -> {
                            boolean useAlternateLayer = random.nextFloat() < settings.useAlternateLayer0Chance();
                            BlockStateProvider provider = useAlternateLayer
                                ? materials.alternateInnerLayer()
                                : materials.innerLayer();
                            this.safeSetBlock(world, pos, provider.getState(random, pos));

                            if ((!settings.placementsRequireLayer0Alternate() || useAlternateLayer)
                                && random.nextFloat() < settings.usePotentialPlacementsChance()) {
                                potentialCrystalPlacements.add(pos);
                            }
                        }
                        case MIDDLE -> this.safeSetBlock(world, pos, materials.middleLayer().getState(random, pos));
                        default -> this.safeSetBlock(world, pos, materials.outerLayer().getState(random, pos));
                    }
                }
            }
        }

        List<IBlockState> innerPlacements = materials.innerPlacements();

        if (innerPlacements.isEmpty()) {
            return;
        }

        for (BlockPos crystalPos : potentialCrystalPlacements) {
            IBlockState crystal = innerPlacements.get(random.nextInt(innerPlacements.size()));

            for (EnumFacing direction : DIRECTIONS) {
                crystal = withFacing(crystal, direction);
                BlockPos placePos = crystalPos.offset(direction);
                IBlockState placeState = world.getBlockState(placePos);

                if (canClusterGrowAt(placeState)) {
                    this.safeSetBlock(world, placePos, crystal);

                    break;
                }
            }
        }
    }

    private void safeSetBlock(World world, BlockPos pos, IBlockState state) {
        if (!this.materials.cannotReplace().test(world.getBlockState(pos))) {
            world.setBlockState(pos, state, FeatureWrites.FLAGS);
        }
    }

    /** As modern vanilla's {@code BuddingAmethystBlock#canClusterGrowAtState}: air or a still water source. */
    private static boolean canClusterGrowAt(IBlockState state) {
        return state.getMaterial() == Material.AIR
            || state.getBlock() == Blocks.WATER && state.getBlock().getMetaFromState(state) == 0;
    }

    /** The state facing a direction, if the block has a property named {@code facing} that allows it. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IBlockState withFacing(IBlockState state, EnumFacing facing) {
        for (IProperty<?> property : state.getPropertyKeys()) {
            if (property instanceof PropertyDirection direction
                && "facing".equals(property.getName())
                && direction.getAllowedValues().contains(facing)) {
                return state.withProperty((IProperty) direction, facing);
            }
        }

        return state;
    }

    record Thresholds(
        double innerAir,
        double innermostBlockLayer,
        double innerCrust,
        double outerCrust,
        double crackSize
    ) {}

    /**
     * The blocks of a geode, as modern vanilla's {@code GeodeBlockSettings}.
     *
     * @param filling the inside, usually air
     * @param alternateInnerLayer the blocks of the inner layer crystals grow from
     * @param innerPlacements the crystals, one chosen per position; a {@code facing} property points them outwards
     * @param cannotReplace the blocks the geode never replaces
     * @param invalidBlocks the blocks that make a distribution point invalid, besides air
     */
    public record Materials(
        BlockStateProvider filling,
        BlockStateProvider innerLayer,
        BlockStateProvider alternateInnerLayer,
        BlockStateProvider middleLayer,
        BlockStateProvider outerLayer,
        List<IBlockState> innerPlacements,
        Predicate<IBlockState> cannotReplace,
        Predicate<IBlockState> invalidBlocks
    ) {
        public Materials {
            Objects.requireNonNull(filling, "filling");
            Objects.requireNonNull(innerLayer, "innerLayer");
            Objects.requireNonNull(alternateInnerLayer, "alternateInnerLayer");
            Objects.requireNonNull(middleLayer, "middleLayer");
            Objects.requireNonNull(outerLayer, "outerLayer");
            innerPlacements = List.copyOf(innerPlacements);
            Objects.requireNonNull(cannotReplace, "cannotReplace");
            Objects.requireNonNull(invalidBlocks, "invalidBlocks");
        }

        /**
         * Modern vanilla's {@code features_cannot_replace} as far as 1.12.2 has it: bedrock, spawners, chests and end
         * portal frames.
         *
         * @param state the block
         * @return {@code true} if a geode may not replace it
         */
        public static boolean featuresCannotReplace(IBlockState state) {
            Block block = state.getBlock();

            return block == Blocks.BEDROCK
                || block == Blocks.MOB_SPAWNER
                || block == Blocks.CHEST
                || block == Blocks.END_PORTAL_FRAME;
        }

        /**
         * Modern vanilla's {@code geode_invalid_blocks} as far as 1.12.2 has it: bedrock, water, lava, ice and packed
         * ice.
         *
         * @param state the block
         * @return {@code true} if it makes a distribution point invalid
         */
        public static boolean geodeInvalidBlocks(IBlockState state) {
            Block block = state.getBlock();

            return block == Blocks.BEDROCK
                || block == Blocks.WATER
                || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA
                || block == Blocks.FLOWING_LAVA
                || block == Blocks.ICE
                || block == Blocks.PACKED_ICE;
        }
    }

    /**
     * The layer thresholds of a geode, as modern vanilla's {@code GeodeLayerSettings}.
     *
     * @param filling the inside
     */
    public record Layers(double filling, double innerLayer, double middleLayer, double outerLayer) {
        /** Modern vanilla's {@code amethyst_geode}. */
        public static final Layers AMETHYST = new Layers(1.7, 2.2, 3.2, 4.2);
    }

    /**
     * The crack of a geode, as modern vanilla's {@code GeodeCrackSettings}.
     *
     * @param generateCrackChance how often a geode has a crack
     * @param crackPointOffset how far the crack reaches
     */
    public record Crack(double generateCrackChance, double baseCrackSize, int crackPointOffset) {
        /** Modern vanilla's {@code amethyst_geode}. */
        public static final Crack AMETHYST = new Crack(0.95, 2.0, 2);
    }

    /**
     * The numbers of a geode, as those of modern vanilla's {@code GeodeConfiguration}.
     *
     * @param layers the layer thresholds
     * @param usePotentialPlacementsChance how often an inner block grows a crystal
     * @param useAlternateLayer0Chance how often an inner block is of the alternate kind
     * @param placementsRequireLayer0Alternate whether crystals grow only from the alternate kind
     * @param outerWallDistance how far the distribution points lie from the origin on each axis
     * @param distributionPoints how many distribution points there are
     * @param pointOffset how much each point shrinks the geode around it
     * @param minGenOffset the low end of the generation box around the origin
     * @param maxGenOffset the high end of the generation box
     * @param noiseMultiplier how much noise roughens the layers
     * @param invalidBlocksThreshold how many invalid distribution points a geode tolerates
     */
    public record Settings(
        Layers layers,
        Crack crack,
        double usePotentialPlacementsChance,
        double useAlternateLayer0Chance,
        boolean placementsRequireLayer0Alternate,
        IntProvider outerWallDistance,
        IntProvider distributionPoints,
        IntProvider pointOffset,
        int minGenOffset,
        int maxGenOffset,
        double noiseMultiplier,
        int invalidBlocksThreshold
    ) {
        /** Modern vanilla's {@code amethyst_geode}. */
        public static final Settings AMETHYST = new Settings(
            Layers.AMETHYST,
            Crack.AMETHYST,
            0.35,
            0.083,
            true,
            IntProvider.uniform(4, 6),
            IntProvider.uniform(3, 4),
            IntProvider.uniform(1, 2),
            -16,
            16,
            0.05,
            1
        );

        public Settings {
            Objects.requireNonNull(layers, "layers");
            Objects.requireNonNull(crack, "crack");
            Objects.requireNonNull(outerWallDistance, "outerWallDistance");
            Objects.requireNonNull(distributionPoints, "distributionPoints");
            Objects.requireNonNull(pointOffset, "pointOffset");

            if (maxGenOffset < minGenOffset) {
                throw new IllegalArgumentException(
                    "maxGenOffset must be at least minGenOffset: " + minGenOffset + ", " + maxGenOffset
                );
            }
        }
    }

    /**
     * A point the geode's shell or crack is shaped around.
     *
     * @param x the X offset from the origin
     * @param y the Y offset from the origin
     * @param z the Z offset from the origin
     * @param offset the distance added to every block's distance to the point
     */
    record Point(int x, int y, int z, int offset) {}
}
