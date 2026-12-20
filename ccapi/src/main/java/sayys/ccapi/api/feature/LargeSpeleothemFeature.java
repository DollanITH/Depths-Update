package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.FloatProvider;
import sayys.ccapi.api.placement.Heightmap;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WritableArea;

/**
 * A pair of large spires, one from the ceiling and one from the floor, possibly bent by wind: modern vanilla's
 * {@code LargeDripstoneFeature}, for any block. They stay inside the {@link WritableArea} of the context.
 */
public final class LargeSpeleothemFeature implements Feature {
    private static final int MIN_COLUMN_HEIGHT = 4;
    /** The farthest a spire's tip drifts in the wind, its radius included. */
    private static final int MAX_WIND_DRIFT = 16;
    /** The scale of the distance from a spire's axis in the curve of its height. */
    private static final double SHAPE_SCALE = 0.384;
    private static final double SHAPE_CURVE = 0.75;
    /** The arc length between the points of a circle tested for stone. */
    private static final float CIRCLE_STEP = 6.0F;
    private static final int MAX_BASE_SEARCH = 10;
    private static final double SHORTENED_CHANCE = 0.2;
    private static final float MIN_SHORTENED_SHARE = 0.8F;
    private static final float SHORTENED_SHARE_RANGE = 0.2F;
    private final IBlockState block;
    private final Predicate<IBlockState> replaceable;
    private final Settings settings;

    /**
     * Creates the feature.
     *
     * @param block the block the spires are made of
     * @param replaceable the blocks the spires grow from besides their own, such as base stone
     * @param settings the shape of the spires
     */
    public LargeSpeleothemFeature(IBlockState block, Predicate<IBlockState> replaceable, Settings settings) {
        this.block = Objects.requireNonNull(block, "block");
        this.replaceable = Objects.requireNonNull(replaceable, "replaceable");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Creates the feature with the shape of modern vanilla's {@code large_dripstone}.
     *
     * @param block the block the spires are made of
     * @param replaceable the blocks the spires grow from besides their own, such as base stone
     */
    public static LargeSpeleothemFeature of(IBlockState block, Predicate<IBlockState> replaceable) {
        return new LargeSpeleothemFeature(block, replaceable, Settings.DRIPSTONE);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();

        if (!Speleothems.isEmptyOrWater(world.getBlockState(origin))) {
            return false;
        }

        Optional<Column> scanned = Column.scan(
            world,
            origin,
            this.settings.floorToCeilingSearchRange(),
            Speleothems::isEmptyOrWater,
            state -> this.isBase(state) || state.getMaterial() == Material.LAVA
        );

        if (scanned.isEmpty()
            || scanned.get().height().isEmpty()
            || scanned.get().height().getAsInt() < MIN_COLUMN_HEIGHT) {
            return false;
        }

        Column column = scanned.get();
        int columnHeight = column.height().getAsInt();
        IntProvider columnRadius = this.settings.columnRadius();
        WritableArea area = context.area();
        int reach = area == null ? Integer.MAX_VALUE : area.distanceToEdge(origin);
        int maxRadius = Math.min(
            MathHelper.clamp(
                (int) (columnHeight * this.settings.maxColumnRadiusToCaveHeightRatio()),
                columnRadius.minInclusive(),
                columnRadius.maxInclusive()
            ),
            reach
        );

        if (maxRadius < columnRadius.minInclusive()) {
            return false;
        }

        int radius = columnRadius.minInclusive() + random.nextInt(maxRadius - columnRadius.minInclusive() + 1);
        Spire stalactite = new Spire(
            atY(origin, column.ceiling().getAsInt() - 1),
            false,
            radius,
            this.settings.stalactiteBluntness().sample(random),
            this.settings.heightScale().sample(random)
        );
        Spire stalagmite = new Spire(
            atY(origin, column.floor().getAsInt() + 1),
            true,
            radius,
            this.settings.stalagmiteBluntness().sample(random),
            this.settings.heightScale().sample(random)
        );
        Wind wind = stalactite.isSuitableForWind() && stalagmite.isSuitableForWind()
            ? new Wind(
                origin.getY(),
                random,
                this.settings.windSpeed(),
                Math.min(MAX_WIND_DRIFT - radius, reach - radius)
            )
            : Wind.NONE;
        boolean stalactiteEmbedded = stalactite.moveBackUntilBaseIsInsideStone(world, wind);
        boolean stalagmiteEmbedded = stalagmite.moveBackUntilBaseIsInsideStone(world, wind);

        if (stalactiteEmbedded) {
            stalactite.placeBlocks(context, random, wind);
        }

        if (stalagmiteEmbedded) {
            stalagmite.placeBlocks(context, random, wind);
        }

        return true;
    }

    private boolean isBase(IBlockState state) {
        return Speleothems.isBase(state, this.block, this.replaceable);
    }

    private static BlockPos atY(BlockPos pos, int y) {
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    /** As modern vanilla's {@code SpeleothemUtils#getSpeleothemHeight}. */
    private static double spireHeight(double distanceFromCenter, double radius, double scale, double bluntness) {
        double distance = Math.max(distanceFromCenter, bluntness);
        double scaled = distance / radius * SHAPE_SCALE;
        double height = scale * (SHAPE_CURVE * Math.pow(scaled, 4.0 / 3.0) - Math.pow(scaled, 2.0 / 3.0) - Math.log(
            scaled
        ) / 3.0);

        return Math.max(height, 0.0) / SHAPE_SCALE * radius;
    }

    /** As modern vanilla's {@code SpeleothemUtils#isCircleMostlyEmbeddedInStone}. */
    private static boolean isCircleMostlyEmbeddedInStone(World world, BlockPos center, int radius) {
        if (Speleothems.isEmptyOrWaterOrLava(world.getBlockState(center))) {
            return false;
        }

        float angleIncrement = CIRCLE_STEP / radius;

        for (float angle = 0.0F; angle < (float) Math.PI * 2.0F; angle += angleIncrement) {
            int dx = (int) (MathHelper.cos(angle) * radius);
            int dz = (int) (MathHelper.sin(angle) * radius);

            if (Speleothems.isEmptyOrWaterOrLava(world.getBlockState(center.add(dx, 0, dz)))) {
                return false;
            }
        }

        return true;
    }

    /**
     * The shape of large speleothems, as modern vanilla's {@code LargeDripstoneConfiguration}.
     *
     * @param floorToCeilingSearchRange how far up and down the floor and ceiling are searched
     * @param columnRadius the radius of the spires
     * @param heightScale how tall the spires are for their radius
     * @param maxColumnRadiusToCaveHeightRatio the largest radius for the height of the cave
     * @param stalactiteBluntness the bluntness of the hanging spire
     * @param stalagmiteBluntness the bluntness of the rising spire
     * @param windSpeed how far wind bends the spires per block
     * @param minRadiusForWind the smallest radius wind bends
     * @param minBluntnessForWind the smallest bluntness wind bends
     */
    public record Settings(
        int floorToCeilingSearchRange,
        IntProvider columnRadius,
        FloatProvider heightScale,
        float maxColumnRadiusToCaveHeightRatio,
        FloatProvider stalactiteBluntness,
        FloatProvider stalagmiteBluntness,
        FloatProvider windSpeed,
        int minRadiusForWind,
        float minBluntnessForWind
    ) {
        /** Modern vanilla's {@code large_dripstone}. */
        public static final Settings DRIPSTONE = new Settings(
            30,
            IntProvider.clamped(IntProvider.uniform(3, 19), 3, 16),
            FloatProvider.uniform(0.4F, 2.0F),
            0.33F,
            FloatProvider.uniform(0.3F, 0.9F),
            FloatProvider.uniform(0.4F, 1.0F),
            FloatProvider.uniform(0.0F, 0.3F),
            4,
            0.6F
        );

        public Settings {
            Objects.requireNonNull(columnRadius, "columnRadius");
            Objects.requireNonNull(heightScale, "heightScale");
            Objects.requireNonNull(stalactiteBluntness, "stalactiteBluntness");
            Objects.requireNonNull(stalagmiteBluntness, "stalagmiteBluntness");
            Objects.requireNonNull(windSpeed, "windSpeed");

            if (floorToCeilingSearchRange < 1) {
                throw new IllegalArgumentException(
                    "floorToCeilingSearchRange must be positive: " + floorToCeilingSearchRange
                );
            }
        }
    }

    private final class Spire {
        private BlockPos root;
        private final boolean pointingUp;
        private int radius;
        private final double bluntness;
        private final double scale;

        private Spire(BlockPos root, boolean pointingUp, int radius, double bluntness, double scale) {
            this.root = root;
            this.pointingUp = pointingUp;
            this.radius = radius;
            this.bluntness = bluntness;
            this.scale = scale;
        }

        private int heightAtRadius(float checkRadius) {
            return (int) spireHeight(checkRadius, this.radius, this.scale, this.bluntness);
        }

        private boolean isSuitableForWind() {
            return this.radius >= LargeSpeleothemFeature.this.settings.minRadiusForWind()
                && this.bluntness >= LargeSpeleothemFeature.this.settings.minBluntnessForWind();
        }

        private boolean moveBackUntilBaseIsInsideStone(World world, Wind wind) {
            while (this.radius > 1) {
                BlockPos candidate = this.root;
                int maxTries = Math.min(MAX_BASE_SEARCH, this.heightAtRadius(0.0F));

                for (int attempt = 0; attempt < maxTries; attempt++) {
                    if (world.getBlockState(candidate).getMaterial() == Material.LAVA) {
                        return false;
                    }

                    if (isCircleMostlyEmbeddedInStone(world, wind.offset(candidate), this.radius)) {
                        this.root = candidate;

                        return true;
                    }

                    candidate = this.pointingUp ? candidate.down() : candidate.up();
                }

                this.radius /= 2;
            }

            return false;
        }

        private void placeBlocks(PlacementContext context, Random random, Wind wind) {
            World world = context.world();
            IBlockState block = LargeSpeleothemFeature.this.block;

            for (int dx = -this.radius; dx <= this.radius; dx++) {
                for (int dz = -this.radius; dz <= this.radius; dz++) {
                    float currentRadius = MathHelper.sqrt((float) (dx * dx + dz * dz));

                    if (currentRadius > this.radius) {
                        continue;
                    }

                    int height = this.heightAtRadius(currentRadius);

                    if (height <= 0) {
                        continue;
                    }

                    if (random.nextFloat() < SHORTENED_CHANCE) {
                        height = (int) (height * (random.nextFloat() * SHORTENED_SHARE_RANGE + MIN_SHORTENED_SHARE));
                    }

                    BlockPos pos = this.root.add(dx, 0, dz);
                    boolean hasBeenOutOfStone = false;
                    int maxY = this.pointingUp
                        ? context.getHeight(Heightmap.WORLD_SURFACE, pos.getX(), pos.getZ())
                        : Integer.MAX_VALUE;

                    for (int i = 0; i < height && pos.getY() < maxY; i++) {
                        BlockPos windAdjusted = wind.offset(pos);
                        IBlockState state = world.getBlockState(windAdjusted);

                        if (Speleothems.isEmptyOrWaterOrLava(state)) {
                            hasBeenOutOfStone = true;
                            world.setBlockState(windAdjusted, block, FeatureWrites.FLAGS);
                        } else if (hasBeenOutOfStone && LargeSpeleothemFeature.this.replaceable.test(state)) {
                            break;
                        }

                        pos = this.pointingUp ? pos.up() : pos.down();
                    }
                }
            }
        }
    }

    private static final class Wind {
        private static final Wind NONE = new Wind();

        private final int originY;
        private final double speedX;
        private final double speedZ;
        private final int maxOffset;
        private final boolean blowing;

        private Wind(int originY, Random random, FloatProvider windSpeed, int maxOffset) {
            float speed = windSpeed.sample(random);
            float direction = random.nextFloat() * (float) Math.PI;
            this.originY = originY;
            this.speedX = MathHelper.cos(direction) * speed;
            this.speedZ = MathHelper.sin(direction) * speed;
            this.maxOffset = maxOffset;
            this.blowing = true;
        }

        private Wind() {
            this.originY = 0;
            this.speedX = 0.0;
            this.speedZ = 0.0;
            this.maxOffset = 0;
            this.blowing = false;
        }

        private BlockPos offset(BlockPos pos) {
            if (!this.blowing) {
                return pos;
            }

            int dy = this.originY - pos.getY();
            int dx = MathHelper.clamp(MathHelper.floor(this.speedX * dy), -this.maxOffset, this.maxOffset);
            int dz = MathHelper.clamp(MathHelper.floor(this.speedZ * dy), -this.maxOffset, this.maxOffset);

            return pos.add(dx, 0, dz);
        }
    }
}
