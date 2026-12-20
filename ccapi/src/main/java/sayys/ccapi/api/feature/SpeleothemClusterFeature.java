package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.FloatProvider;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Fills an area of a cave with stalactites and stalagmites that grow towards each other, on layers of base blocks, with
 * some pools of water on the floor.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.SpeleothemClusterFeature}. Pools may only
 * touch {@link BaseStone} or water.</p>
 *
 * @param baseBlock the base block, such as dripstone block
 * @param replaceable the blocks base blocks may replace
 * @param settings the numbers of the cluster
 * @param placementOptions where speleothems go and whether they grow through water
 */
public record SpeleothemClusterFeature(
    IBlockState baseBlock,
    SpeleothemShape pointedBlock,
    Predicate<IBlockState> replaceable,
    Settings settings,
    PlacementOptions placementOptions
) implements Feature {
    public SpeleothemClusterFeature {
        Objects.requireNonNull(baseBlock, "baseBlock");
        Objects.requireNonNull(pointedBlock, "pointedBlock");
        Objects.requireNonNull(replaceable, "replaceable");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(placementOptions, "placementOptions");
    }

    /**
     * Creates a cluster on floors and ceilings, as modern vanilla's dripstone clusters: {@link PlacementOptions#DEFAULT}.
     *
     * @param baseBlock the base block, such as dripstone block
     * @param replaceable the blocks base blocks may replace
     * @param settings the numbers of the cluster
     */
    public SpeleothemClusterFeature(
        IBlockState baseBlock,
        SpeleothemShape pointedBlock,
        Predicate<IBlockState> replaceable,
        Settings settings
    ) {
        this(baseBlock, pointedBlock, replaceable, settings, PlacementOptions.DEFAULT);
    }

    /**
     * Returns the feature with the numbers of modern vanilla's {@code dripstone_cluster}.
     *
     * @param replaceable the blocks base blocks may replace
     */
    public static SpeleothemClusterFeature of(
        IBlockState baseBlock,
        SpeleothemShape pointedBlock,
        Predicate<IBlockState> replaceable
    ) {
        return new SpeleothemClusterFeature(baseBlock, pointedBlock, replaceable, Settings.DRIPSTONE);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();

        if (!Speleothems.isEmptyOrWater(world.getBlockState(origin))) {
            return false;
        }

        int clusterHeight = this.settings.height().sample(random);
        float chanceOfWater = this.settings.wetness().sample(random);
        float clusterDensity = this.settings.density().sample(random);
        int xRadius = this.settings.radius().sample(random);
        int zRadius = this.settings.radius().sample(random);

        for (int dx = -xRadius; dx <= xRadius; dx++) {
            for (int dz = -zRadius; dz <= zRadius; dz++) {
                BlockPos pos = origin.add(dx, 0, dz);

                if (context.isWritable(pos)) {
                    double chance = this.chanceOfSpeleothem(xRadius, zRadius, dx, dz);
                    this.placeColumn(world, random, pos, dx, dz, chanceOfWater, chance, clusterHeight, clusterDensity);
                }
            }
        }

        return true;
    }

    private void placeColumn(
        World world,
        Random random,
        BlockPos pos,
        int dx,
        int dz,
        float chanceOfWater,
        double chance,
        int clusterHeight,
        float clusterDensity
    ) {
        Predicate<IBlockState> canPlace = this.placementOptions.allowWaterPlacement()
            ? Speleothems::isEmptyOrWater
            : Speleothems::isAir;
        Optional<Column> scanned = Column.scan(
            world,
            pos,
            this.settings.floorToCeilingSearchRange(),
            canPlace,
            Speleothems::isNeitherEmptyNorWater
        );

        if (scanned.isEmpty()) {
            return;
        }

        Column scannedColumn = scanned.get();
        Column placementColumn = this.placementOptions.placementMode().filter(scannedColumn);
        OptionalInt ceiling = placementColumn.ceiling();
        OptionalInt baseFloor = placementColumn.floor();

        if (ceiling.isEmpty() && baseFloor.isEmpty()) {
            return;
        }

        boolean wantPool = random.nextFloat() < chanceOfWater;
        Column column;

        if (wantPool && baseFloor.isPresent() && this.canPlacePool(world, atY(pos, baseFloor.getAsInt()))) {
            int baseFloorY = baseFloor.getAsInt();
            column = placementColumn.withFloor(OptionalInt.of(baseFloorY - 1));
            world.setBlockState(atY(pos, baseFloorY), Blocks.WATER.getDefaultState(), FeatureWrites.FLAGS);
        } else {
            column = placementColumn;
        }

        OptionalInt floor = column.floor();
        boolean wantStalactite = random.nextDouble() < chance;
        int stalactiteHeight;

        if (ceiling.isPresent() && wantStalactite && !isLava(world, atY(pos, ceiling.getAsInt()))) {
            int thickness = this.settings.speleothemBlockLayerThickness().sample(random);
            this.replaceBlocksWithBaseBlocks(world, atY(pos, ceiling.getAsInt()), thickness, EnumFacing.UP);
            int maxHeight = this.placementOptions.placementMode() == PlacementMode.FLOOR_AND_CEILING
                && floor.isPresent()
                    ? Math.min(clusterHeight, ceiling.getAsInt() - floor.getAsInt())
                    : this.maxHeightForColumn(scannedColumn, clusterHeight);
            stalactiteHeight = this.speleothemHeight(random, dx, dz, clusterDensity, maxHeight);
        } else {
            stalactiteHeight = 0;
        }

        boolean wantStalagmite = random.nextDouble() < chance;
        int stalagmiteHeight;

        if (floor.isPresent() && wantStalagmite && !isLava(world, atY(pos, floor.getAsInt()))) {
            int thickness = this.settings.speleothemBlockLayerThickness().sample(random);
            this.replaceBlocksWithBaseBlocks(world, atY(pos, floor.getAsInt()), thickness, EnumFacing.DOWN);
            stalagmiteHeight = ceiling.isPresent()
                ? Math.max(
                    0,
                    stalactiteHeight + Speleothems.between(
                        random,
                        -this.settings.maxStalagmiteStalactiteHeightDiff(),
                        this.settings.maxStalagmiteStalactiteHeightDiff()
                    )
                )
                : this.speleothemHeight(
                    random,
                    dx,
                    dz,
                    clusterDensity,
                    this.maxHeightForColumn(scannedColumn, clusterHeight)
                );
        } else {
            stalagmiteHeight = 0;
        }

        int actualStalactiteHeight;
        int actualStalagmiteHeight;

        if (ceiling.isPresent()
            && floor.isPresent()
            && ceiling.getAsInt() - stalactiteHeight <= floor.getAsInt() + stalagmiteHeight) {
            int floorY = floor.getAsInt();
            int ceilingY = ceiling.getAsInt();
            int lowestStalactiteBottom = Math.max(ceilingY - stalactiteHeight, floorY + 1);
            int highestStalagmiteTop = Math.min(floorY + stalagmiteHeight, ceilingY - 1);
            int stalactiteBottom = Speleothems.between(random, lowestStalactiteBottom, highestStalagmiteTop + 1);
            actualStalactiteHeight = ceilingY - stalactiteBottom;
            actualStalagmiteHeight = stalactiteBottom - 1 - floorY;
        } else {
            actualStalactiteHeight = stalactiteHeight;
            actualStalagmiteHeight = stalagmiteHeight;
        }

        if (ceiling.isPresent()) {
            actualStalactiteHeight = availableHeight(
                world,
                atY(pos, ceiling.getAsInt() - 1),
                EnumFacing.DOWN,
                actualStalactiteHeight,
                canPlace
            );
        }

        if (floor.isPresent()) {
            actualStalagmiteHeight = availableHeight(
                world,
                atY(pos, floor.getAsInt() + 1),
                EnumFacing.UP,
                actualStalagmiteHeight,
                canPlace
            );
        }

        boolean mergeTips = random.nextBoolean()
            && actualStalactiteHeight > 0
            && actualStalagmiteHeight > 0
            && column.height().isPresent()
            && actualStalactiteHeight + actualStalagmiteHeight == column.height().getAsInt();

        if (ceiling.isPresent()) {
            Speleothems.grow(
                world,
                atY(pos, ceiling.getAsInt() - 1),
                EnumFacing.DOWN,
                actualStalactiteHeight,
                mergeTips,
                this.baseBlock,
                this.pointedBlock,
                this.replaceable
            );
        }

        if (floor.isPresent()) {
            Speleothems.grow(
                world,
                atY(pos, floor.getAsInt() + 1),
                EnumFacing.UP,
                actualStalagmiteHeight,
                mergeTips,
                this.baseBlock,
                this.pointedBlock,
                this.replaceable
            );
        }
    }

    /**
     * Returns the tallest a speleothem may grow in a column outside {@link PlacementMode#FLOOR_AND_CEILING}: the
     * cluster's height, capped by the scanned column's height where it has one.
     */
    int maxHeightForColumn(Column scannedColumn, int clusterHeight) {
        OptionalInt height = scannedColumn.height();

        return this.placementOptions.placementMode() != PlacementMode.FLOOR_AND_CEILING && height.isPresent()
            ? Math.min(clusterHeight, height.getAsInt())
            : clusterHeight;
    }

    /** Shortens a speleothem to the blocks free for it in front of its base. */
    private static int availableHeight(
        World world,
        BlockPos base,
        EnumFacing direction,
        int desiredHeight,
        Predicate<IBlockState> canPlace
    ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(base);
        int available = 0;

        while (available < desiredHeight && canPlace.test(world.getBlockState(pos))) {
            available++;
            pos.move(direction);
        }

        return available;
    }

    private static BlockPos atY(BlockPos pos, int y) {
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    private static boolean isLava(World world, BlockPos pos) {
        return world.getBlockState(pos).getMaterial() == Material.LAVA;
    }

    private int speleothemHeight(Random random, int dx, int dz, float clusterDensity, int maxHeight) {
        if (random.nextFloat() > clusterDensity) {
            return 0;
        }

        int distanceFromCenter = Math.abs(dx) + Math.abs(dz);
        float heightMean = (float) Speleothems.clampedMap(
            distanceFromCenter,
            0.0,
            this.settings.maxDistanceFromCenterAffectingHeightBias(),
            maxHeight / 2.0,
            0.0
        );

        return (int) Math.clamp(
            Speleothems.normal(random, heightMean, this.settings.heightDeviation()),
            0.0F,
            (float) maxHeight
        );
    }

    private boolean canPlacePool(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);

        if (state.getMaterial() == Material.WATER
            || state.getBlock() == this.baseBlock.getBlock()
            || state.getBlock() == this.pointedBlock.block()) {
            return false;
        }

        if (world.getBlockState(pos.up()).getMaterial() == Material.WATER) {
            return false;
        }

        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            if (!canBeAdjacentToWater(world, pos.offset(direction))) {
                return false;
            }
        }

        return canBeAdjacentToWater(world, pos.down());
    }

    private static boolean canBeAdjacentToWater(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);

        return BaseStone.test(state) || state.getMaterial() == Material.WATER;
    }

    private void replaceBlocksWithBaseBlocks(World world, BlockPos first, int maxCount, EnumFacing direction) {
        BlockPos pos = first;

        for (int i = 0; i < maxCount; i++) {
            if (!Speleothems.placeBaseBlockIfPossible(world, pos, this.baseBlock, this.replaceable)) {
                return;
            }

            pos = pos.offset(direction);
        }
    }

    private double chanceOfSpeleothem(int xRadius, int zRadius, int dx, int dz) {
        int distanceFromEdge = Math.min(xRadius - Math.abs(dx), zRadius - Math.abs(dz));

        return Speleothems.clampedMap(
            (float) distanceFromEdge,
            0.0F,
            (float) this.settings.maxDistanceFromEdgeAffectingChanceOfSpeleothem(),
            this.settings.chanceOfSpeleothemAtMaxDistanceFromCenter(),
            1.0F
        );
    }

    /**
     * Where a cluster places speleothems and whether they grow through water, as modern vanilla's
     * {@code SpeleothemClusterFeature.PlacementOptions} without its {@code base_block_transformer}.
     */
    @Experimental
    public enum PlacementMode {
        /** Stalactites and stalagmites, growing towards each other. */
        FLOOR_AND_CEILING,
        /** Stalagmites only. */
        FLOOR_ONLY,
        /** Stalactites only. */
        CEILING_ONLY;

        /** Returns a scanned column with only the ends this mode places on. */
        public Column filter(Column scanned) {
            return new Column(
                this == CEILING_ONLY ? OptionalInt.empty() : scanned.floor(),
                this == FLOOR_ONLY ? OptionalInt.empty() : scanned.ceiling()
            );
        }
    }

    /**
     * Where a cluster places speleothems and whether they grow through water, as modern vanilla's
     * {@code SpeleothemClusterFeature.PlacementOptions}. Its {@code base_block_transformer}, which marks the first
     * block of an icicle as attached, has no counterpart: the metadata of a speleothem block has no room for it, so a
     * block derives it in {@code getActualState}.
     *
     * @param placementMode on floors, ceilings or both
     * @param allowWaterPlacement whether speleothems grow through water as well as air
     */
    @Experimental
    public record PlacementOptions(PlacementMode placementMode, boolean allowWaterPlacement) {
        /** Modern vanilla's default, the dripstone cluster's: floors and ceilings, through water. */
        public static final PlacementOptions DEFAULT = new PlacementOptions(PlacementMode.FLOOR_AND_CEILING, true);

        public PlacementOptions {
            Objects.requireNonNull(placementMode, "placementMode");
        }
    }

    /**
     * The numbers of a cluster, as modern vanilla's {@code DripstoneClusterConfiguration}.
     *
     * @param floorToCeilingSearchRange how far the floor and ceiling of each column are searched
     * @param height the height of the cluster
     * @param radius its radius, sampled for X and Z apart
     * @param maxStalagmiteStalactiteHeightDiff how much a stalagmite may differ from the stalactite above
     * @param heightDeviation the deviation of speleothem heights
     * @param speleothemBlockLayerThickness the thickness of base blocks behind a speleothem
     * @param density the share of columns with speleothems
     * @param wetness the chance of a pool per column
     * @param chanceOfSpeleothemAtMaxDistanceFromCenter the chance of a speleothem at the edge
     * @param maxDistanceFromEdgeAffectingChanceOfSpeleothem how far from the edge that chance rises to 1
     * @param maxDistanceFromCenterAffectingHeightBias how far from the center speleothems get shorter
     */
    public record Settings(
        int floorToCeilingSearchRange,
        IntProvider height,
        IntProvider radius,
        int maxStalagmiteStalactiteHeightDiff,
        int heightDeviation,
        IntProvider speleothemBlockLayerThickness,
        FloatProvider density,
        FloatProvider wetness,
        float chanceOfSpeleothemAtMaxDistanceFromCenter,
        int maxDistanceFromEdgeAffectingChanceOfSpeleothem,
        int maxDistanceFromCenterAffectingHeightBias
    ) {
        /** Modern vanilla's {@code dripstone_cluster}. */
        public static final Settings DRIPSTONE = new Settings(
            12,
            IntProvider.uniform(3, 6),
            IntProvider.uniform(2, 8),
            1,
            3,
            IntProvider.uniform(2, 4),
            FloatProvider.uniform(0.3F, 0.7F),
            FloatProvider.clampedNormal(0.1F, 0.3F, 0.1F, 0.9F),
            0.1F,
            3,
            8
        );

        public Settings {
            Objects.requireNonNull(height, "height");
            Objects.requireNonNull(radius, "radius");
            Objects.requireNonNull(speleothemBlockLayerThickness, "speleothemBlockLayerThickness");
            Objects.requireNonNull(density, "density");
            Objects.requireNonNull(wetness, "wetness");
        }
    }
}
