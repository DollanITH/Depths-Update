package sayys.ccapi.api.feature;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.Supplier;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.Heightmap;
import sayys.ccapi.api.placement.HostStones;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.RuleTest;

/**
 * An ore blob: spheres along a random line, replacing the blocks its targets match, as modern vanilla's
 * {@code OreFeature}.
 *
 * <p>Each target pairs a host block with the ore placed in it, such as iron ore in stone and deepslate iron ore in
 * deepslate. Blocks in chunks that are not loaded are left alone.</p>
 */
public final class OreFeature implements Feature {
    /** Stone, granite, diorite and andesite: modern vanilla's {@code stone_ore_replaceables}. */
    public static final Predicate<IBlockState> NATURAL_STONE = state -> state.getBlock() == Blocks.STONE
        && state.getValue(BlockStone.VARIANT).isNatural();

    private static final int MAX_SIZE = 64;
    private static final float SPREAD_DIVISOR = 8.0F;
    private static final float RADIUS_SIZE_DIVISOR = 16.0F;
    /** The blocks the ends of the vein lie below or above the origin, at most. */
    private static final int Y_SPREAD = 2;
    private static final double REMOVED_SPHERE = -1.0;

    private final Supplier<List<BlockReplacement>> targets;
    private final int size;
    private final float discardChanceOnAirExposure;
    private volatile List<BlockReplacement> resolved;

    private OreFeature(Supplier<List<BlockReplacement>> targets, int size, float discardChanceOnAirExposure) {
        if (size < 0 || size > MAX_SIZE) {
            throw new IllegalArgumentException("Size must lie within 0 and " + MAX_SIZE + ": " + size);
        }

        if (!(discardChanceOnAirExposure >= 0.0F && discardChanceOnAirExposure <= 1.0F)) {
            throw new IllegalArgumentException("Discard chance must lie within 0 and 1: " + discardChanceOnAirExposure);
        }

        this.targets = targets;
        this.size = size;
        this.discardChanceOnAirExposure = discardChanceOnAirExposure;
    }

    /**
     * Creates an ore feature.
     *
     * @param targets the replacements, tried in order for each block
     * @param size the number of spheres, from 0 to 64
     * @param discardChanceOnAirExposure the chance to skip a block next to air, from 0 to 1
     */
    public OreFeature(List<BlockReplacement> targets, int size, float discardChanceOnAirExposure) {
        this(supplierOf(targets), size, discardChanceOnAirExposure);
    }

    /**
     * Creates an ore feature that also places next to air.
     *
     * @param targets the replacements, tried in order for each block
     * @param size the number of spheres, from 0 to 64
     */
    public OreFeature(List<BlockReplacement> targets, int size) {
        this(targets, size, 0.0F);
    }

    /**
     * Creates an ore feature with one target.
     *
     * @param target matches the blocks to replace
     * @param state the ore
     * @param size the number of spheres, from 0 to 64
     */
    public OreFeature(Predicate<IBlockState> target, IBlockState state, int size) {
        this(List.of(BlockReplacement.replace(target, state)), size);
    }

    /**
     * Creates an ore feature with one target that may look at the block's position.
     *
     * @param target matches the blocks to replace
     * @param state the ore
     * @param size the number of spheres, from 0 to 64
     */
    public OreFeature(RuleTest target, IBlockState state, int size) {
        this(List.of(BlockReplacement.replace(target, state)), size);
    }

    /**
     * Returns an ore feature placing an ore in natural stone and its variants in the registered
     * {@link HostStones}. The hosts are read when the feature first generates, so hosts registered later during
     * mod loading count as well.
     *
     * @param ore the ore placed in stone
     * @param size the number of spheres, from 0 to 64
     * @param discardChanceOnAirExposure the chance to skip a block next to air, from 0 to 1
     */
    public static OreFeature hosted(IBlockState ore, int size, float discardChanceOnAirExposure) {
        Objects.requireNonNull(ore, "ore");

        return new OreFeature(() -> {
            List<BlockReplacement> targets = new ArrayList<>();
            targets.add(BlockReplacement.replace(NATURAL_STONE, ore));

            for (HostStones.Host host : HostStones.registered()) {
                IBlockState variant = host.variant().apply(ore);

                if (variant != null) {
                    targets.add(BlockReplacement.replace(host.host(), variant));
                }
            }

            return List.copyOf(targets);
        }, size, discardChanceOnAirExposure);
    }

    /**
     * Returns an ore feature placing an ore in natural stone and its variants in the registered host stones,
     * also next to air.
     *
     * @param ore the ore placed in stone
     * @param size the number of spheres, from 0 to 64
     */
    public static OreFeature hosted(IBlockState ore, int size) {
        return hosted(ore, size, 0.0F);
    }

    private static Supplier<List<BlockReplacement>> supplierOf(List<BlockReplacement> targets) {
        List<BlockReplacement> copy = List.copyOf(targets);

        return () -> copy;
    }

    /** Returns the replacements, tried in order for each block. */
    public List<BlockReplacement> targets() {
        List<BlockReplacement> result = this.resolved;

        if (result == null) {
            result = this.targets.get();
            this.resolved = result;
        }

        return result;
    }

    /**
     * Returns the number of spheres.
     *
     * @return the size
     */
    public int size() {
        return this.size;
    }

    /**
     * Returns the chance to skip a block next to air.
     *
     * @return the chance, from 0 to 1
     */
    public float discardChanceOnAirExposure() {
        return this.discardChanceOnAirExposure;
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        float angle = random.nextFloat() * (float) Math.PI;
        float spread = this.size / SPREAD_DIVISOR;
        int maxRadius = MathHelper.ceil((this.size / RADIUS_SIZE_DIVISOR * 2.0F + 1.0F) / 2.0F);
        double startX = origin.getX() + Math.sin(angle) * spread;
        double endX = origin.getX() - Math.sin(angle) * spread;
        double startZ = origin.getZ() + Math.cos(angle) * spread;
        double endZ = origin.getZ() - Math.cos(angle) * spread;
        double startY = origin.getY() + random.nextInt(Y_SPREAD + 1) - Y_SPREAD;
        double endY = origin.getY() + random.nextInt(Y_SPREAD + 1) - Y_SPREAD;
        int minX = origin.getX() - MathHelper.ceil(spread) - maxRadius;
        int minY = origin.getY() - Y_SPREAD - maxRadius;
        int minZ = origin.getZ() - MathHelper.ceil(spread) - maxRadius;
        int sizeXZ = 2 * (MathHelper.ceil(spread) + maxRadius);

        for (int probeX = minX; probeX < minX + sizeXZ; probeX++) {
            for (int probeZ = minZ; probeZ < minZ + sizeXZ; probeZ++) {
                if (context.world().isBlockLoaded(new BlockPos(probeX, 0, probeZ))
                    && context.isHeightAtLeast(Heightmap.OCEAN_FLOOR, probeX, probeZ, minY)) {
                    return this.doPlace(
                        context.world(),
                        random,
                        new Line(startX, endX, startY, endY, startZ, endZ),
                        minX,
                        minZ,
                        sizeXZ
                    );
                }
            }
        }

        return false;
    }

    private boolean doPlace(World world, Random random, Line line, int minX, int minZ, int sizeXZ) {
        double[] sphereX = new double[this.size];
        double[] sphereY = new double[this.size];
        double[] sphereZ = new double[this.size];
        double[] sphereRadius = new double[this.size];
        double maxSphereRadius = 0.0;

        for (int sphere = 0; sphere < this.size; sphere++) {
            float progress = (float) sphere / this.size;
            sphereX[sphere] = lerp(progress, line.startX(), line.endX());
            sphereY[sphere] = lerp(progress, line.startY(), line.endY());
            sphereZ[sphere] = lerp(progress, line.startZ(), line.endZ());
            double sizeShare = random.nextDouble() * this.size / RADIUS_SIZE_DIVISOR;
            sphereRadius[sphere] = ((MathHelper.sin((float) Math.PI * progress) + 1.0F) * sizeShare + 1.0) / 2.0;
            maxSphereRadius = Math.max(maxSphereRadius, sphereRadius[sphere]);
        }

        removeEnclosedSpheres(sphereRadius, line.length() / this.size, maxSphereRadius);

        HeightInfo height = CCAPI.getHeightInfo(world);
        int maxX = minX + sizeXZ - 1;
        int maxZ = minZ + sizeXZ - 1;
        int[] columnMinY = new int[sizeXZ * sizeXZ];
        int[] columnMaxY = new int[sizeXZ * sizeXZ];
        Arrays.fill(columnMinY, Integer.MAX_VALUE);
        Arrays.fill(columnMaxY, Integer.MIN_VALUE);

        for (int sphere = 0; sphere < this.size; sphere++) {
            double radius = sphereRadius[sphere];

            if (radius < 0.0) {
                continue;
            }

            double radiusSquared = radius * radius;
            double centerX = sphereX[sphere];
            double centerY = sphereY[sphere];
            double centerZ = sphereZ[sphere];
            int sphereMinX = Math.max(MathHelper.floor(centerX - radius), minX);
            int sphereMinZ = Math.max(MathHelper.floor(centerZ - radius), minZ);
            int sphereMaxX = Math.clamp(MathHelper.floor(centerX + radius), sphereMinX, maxX);
            int sphereMaxZ = Math.clamp(MathHelper.floor(centerZ + radius), sphereMinZ, maxZ);

            for (int x = sphereMinX; x <= sphereMaxX; x++) {
                double offsetX = x + 0.5 - centerX;
                double remainingAfterX = radiusSquared - offsetX * offsetX;

                if (remainingAfterX <= 0.0) {
                    continue;
                }

                for (int z = sphereMinZ; z <= sphereMaxZ; z++) {
                    double offsetZ = z + 0.5 - centerZ;
                    double remaining = remainingAfterX - offsetZ * offsetZ;

                    if (remaining <= 0.0) {
                        continue;
                    }

                    double halfSpan = Math.sqrt(remaining);
                    int low = Math.max(MathHelper.floor(centerY - 0.5 - halfSpan) + 1, height.minY());
                    int high = Math.min(MathHelper.ceil(centerY - 0.5 + halfSpan) - 1, height.maxY());

                    if (low <= high) {
                        int column = (x - minX) * sizeXZ + z - minZ;
                        columnMinY[column] = Math.min(columnMinY[column], low);
                        columnMaxY[column] = Math.max(columnMaxY[column], high);
                    }
                }
            }
        }

        return this.placeColumns(world, random, minX, minZ, sizeXZ, columnMinY, columnMaxY) > 0;
    }

    /** Marks the spheres that lie inside a larger one, which add nothing; centres lie {@code step} apart. */
    private static void removeEnclosedSpheres(double[] sphereRadius, double step, double maxSphereRadius) {
        for (int first = 0; first < sphereRadius.length - 1; first++) {
            if (sphereRadius[first] <= 0.0) {
                continue;
            }

            for (int second = first + 1; second < sphereRadius.length; second++) {
                if (sphereRadius[second] <= 0.0) {
                    continue;
                }

                double distance = (second - first) * step;
                double radiusDifference = sphereRadius[first] - sphereRadius[second];

                if (radiusDifference * radiusDifference > distance * distance) {
                    if (radiusDifference <= 0.0) {
                        sphereRadius[first] = REMOVED_SPHERE;

                        break;
                    }

                    sphereRadius[second] = REMOVED_SPHERE;
                }

                if (distance > maxSphereRadius) {
                    break;
                }
            }
        }
    }

    private int placeColumns(
        World world,
        Random random,
        int minX,
        int minZ,
        int sizeXZ,
        int[] columnMinY,
        int[] columnMaxY
    ) {
        int placed = 0;
        BlockPos.MutableBlockPos orePos = new BlockPos.MutableBlockPos();
        List<BlockReplacement> targets = this.targets();

        for (int column = 0; column < columnMinY.length; column++) {
            int x = minX + column / sizeXZ;
            int z = minZ + column % sizeXZ;

            for (int y = columnMinY[column]; y <= columnMaxY[column]; y++) {
                orePos.setPos(x, y, z);

                if (!world.isBlockLoaded(orePos)) {
                    continue;
                }

                IBlockState state = world.getBlockState(orePos);

                for (BlockReplacement target : targets) {
                    if (target.target().test(state, orePos, random)) {
                        if (this.shouldSkipAirCheck(random) || !isAdjacentToAir(world, orePos)) {
                            world.setBlockState(orePos, target.state(), FeatureWrites.FLAGS);
                            placed++;
                        }

                        break;
                    }
                }
            }
        }

        return placed;
    }

    private boolean shouldSkipAirCheck(Random random) {
        if (this.discardChanceOnAirExposure <= 0.0F) {
            return true;
        }

        if (this.discardChanceOnAirExposure >= 1.0F) {
            return false;
        }

        return random.nextFloat() >= this.discardChanceOnAirExposure;
    }

    private static boolean isAdjacentToAir(World world, BlockPos pos) {
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();

        for (EnumFacing facing : EnumFacing.values()) {
            neighbour.setPos(
                pos.getX() + facing.getXOffset(),
                pos.getY() + facing.getYOffset(),
                pos.getZ() + facing.getZOffset()
            );

            if (world.isBlockLoaded(neighbour) && world.isAirBlock(neighbour)) {
                return true;
            }
        }

        return false;
    }

    private static double lerp(double delta, double start, double end) {
        return start + delta * (end - start);
    }

    /** The line a vein's spheres lie along. */
    private record Line(double startX, double endX, double startY, double endY, double startZ, double endZ) {
        double length() {
            double x = this.endX - this.startX;
            double y = this.endY - this.startY;
            double z = this.endZ - this.startZ;

            return Math.sqrt(x * x + y * y + z * z);
        }
    }
}
