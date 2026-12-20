package sayys.ccapi.api.underground;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.core.TunnelShape;

/**
 * Underground settings of a world: lava level, sea level, the cave fluid per height and the vanilla features
 * that are switched off. A typed view of the world's policy ({@link CCAPI#getPolicy}) for the values carvers
 * read per block; resolved when a world loads and immutable afterwards.
 */
public final class UndergroundSettings {
    /** Lava level of dimensions with an extended height when {@link PolicyKeys#LAVA_LEVEL} is {@code auto}. */
    public static final int DEFAULT_LAVA_LEVEL = -54;

    /**
     * Lava level of dimensions with the vanilla height when {@link PolicyKeys#LAVA_LEVEL} is {@code auto}. Vanilla
     * carvers fill where {@code y - 1 < 10}, which is below this level.
     */
    public static final int VANILLA_LAVA_LEVEL = 11;

    /** Sea level unless set otherwise. */
    public static final int DEFAULT_SEA_LEVEL = 63;

    /** Settings of a dimension with the vanilla height and nothing configured. */
    public static final UndergroundSettings VANILLA = new UndergroundSettings(
        VANILLA_LAVA_LEVEL,
        DEFAULT_SEA_LEVEL,
        0,
        new IBlockState[1],
        Set.of()
    );

    /**
     * Where and how often a vanilla carver starts, and how wide it carves. Start heights are drawn as vanilla does,
     * {@code minY + rand(rand(maxY - minY - 8) + 8)}, so lower starts are rarer.
     *
     * @param chance one chunk in this many starts the carver
     * @param maxTunnels the most tunnels a chunk starts (caves only)
     * @param minY the lowest start height
     * @param maxY the start heights lie below this Y
     * @param roomChance one start in this many begins with a room (caves only)
     * @param radiusMultiplier scales the width of what the carver carves
     * @param vanilla whether every value is vanilla's for the dimension, so that vanilla's own code can run
     */
    public record Carver(
        int chance,
        int maxTunnels,
        int minY,
        int maxY,
        int roomChance,
        double radiusMultiplier,
        boolean vanilla
    ) {
        /** The cave carver of a dimension with the vanilla height. */
        public static final Carver VANILLA_CAVES = new Carver(7, 15, 0, 128, 4, 1.0, true);
        /** The ravine carver. */
        public static final Carver VANILLA_RAVINES = new Carver(50, 1, 20, 68, 1, 1.0, true);

        /**
         * Validates the values.
         *
         * @throws IllegalArgumentException if a chance or count is below 1, the radius multiplier is not positive or
         *     the start range is empty
         */
        public Carver {
            if (chance < 1 || maxTunnels < 1 || roomChance < 1) {
                throw new IllegalArgumentException("Chances and counts must be at least 1");
            }

            if (!(radiusMultiplier > 0.0)) {
                throw new IllegalArgumentException("Radius multiplier must be positive: " + radiusMultiplier);
            }

            if (maxY <= minY) {
                throw new IllegalArgumentException("Start range is empty: " + minY + ".." + maxY);
            }
        }

        /** Returns the range vanilla's start height formula draws from: {@code maxY - minY - 8}, at least 8. */
        public int startRange() {
            return Math.max(
                TunnelShape.LEGACY_MIN_START_RANGE,
                this.maxY - this.minY - TunnelShape.LEGACY_MIN_START_RANGE
            );
        }
    }

    /**
     * A bedrock floor or ceiling: the floor Caves &amp; Cliffs API places in extended dimensions and, at vanilla height, in
     * place of the floors and the Nether ceiling of vanilla generators.
     *
     * @param layers the number of layers, 0 for none
     * @param flat whether every layer is bedrock instead of the bedrock thinning out away from the edge
     */
    public record BedrockFloor(int layers, boolean flat) {
        /** Vanilla's floor: five layers, thinning out upwards. */
        public static final BedrockFloor VANILLA = new BedrockFloor(5, false);

        /**
         * Validates the layers.
         *
         * @throws IllegalArgumentException if the layers lie outside 0 to 16
         */
        public BedrockFloor {
            if (layers < 0 || layers > SectionPos.SECTION_SIZE) {
                throw new IllegalArgumentException(
                    "Bedrock layers must lie within 0 and " + SectionPos.SECTION_SIZE + ": " + layers
                );
            }
        }
    }

    private final int lavaLevel;
    private final int seaLevel;
    private final int minY;
    private final @Nullable IBlockState[] caveFluids;
    private final boolean[] carvingAllowed;
    private final Set<VanillaFeature> disabledFeatures;
    private final Carver caves;
    private final Carver ravines;
    private final BedrockFloor bedrockFloor;
    private final BedrockFloor bedrockCeiling;

    /**
     * Creates settings with vanilla carvers and bedrock floor, carving everywhere.
     *
     * @param lavaLevel the Y below which carved space fills with the cave fluid
     * @param seaLevel the sea level underground generation assumes, for example for aquifers
     * @param minY the Y of the first entry of {@code caveFluids}
     * @param caveFluids the cave fluid per height from {@code minY} up, {@code null} entries for the lava each
     *     carver places by default; heights outside take the nearest entry
     * @param disabledFeatures the features that are switched off
     */
    public UndergroundSettings(
        int lavaLevel,
        int seaLevel,
        int minY,
        @Nullable IBlockState[] caveFluids,
        Set<VanillaFeature> disabledFeatures
    ) {
        this(
            lavaLevel,
            seaLevel,
            minY,
            caveFluids,
            allTrue(caveFluids.length),
            disabledFeatures,
            Carver.VANILLA_CAVES,
            Carver.VANILLA_RAVINES,
            BedrockFloor.VANILLA,
            BedrockFloor.VANILLA
        );
    }

    /**
     * Creates settings.
     *
     * @param lavaLevel the Y below which carved space fills with the cave fluid
     * @param seaLevel the sea level underground generation assumes, for example for aquifers
     * @param minY the Y of the first entry of {@code caveFluids} and {@code carvingAllowed}
     * @param caveFluids the cave fluid per height from {@code minY} up, {@code null} entries for the lava each
     *     carver places by default; heights outside take the nearest entry
     * @param carvingAllowed whether the vanilla carvers carve, per height from {@code minY} up, as long as
     *     {@code caveFluids}
     * @param disabledFeatures the features that are switched off
     * @param bedrockCeiling the bedrock ceiling of vanilla Nether generators
     */
    public UndergroundSettings(
        int lavaLevel,
        int seaLevel,
        int minY,
        @Nullable IBlockState[] caveFluids,
        boolean[] carvingAllowed,
        Set<VanillaFeature> disabledFeatures,
        Carver caves,
        Carver ravines,
        BedrockFloor bedrockFloor,
        BedrockFloor bedrockCeiling
    ) {
        if (caveFluids.length == 0 || carvingAllowed.length != caveFluids.length) {
            throw new IllegalArgumentException("Cave fluids and carving must cover the same heights, at least one");
        }

        this.lavaLevel = lavaLevel;
        this.seaLevel = seaLevel;
        this.minY = minY;
        this.caveFluids = caveFluids.clone();
        this.carvingAllowed = carvingAllowed.clone();
        this.disabledFeatures = disabledFeatures.isEmpty()
            ? Set.of()
            : Collections.unmodifiableSet(EnumSet.copyOf(disabledFeatures));
        this.caves = Objects.requireNonNull(caves, "caves");
        this.ravines = Objects.requireNonNull(ravines, "ravines");
        this.bedrockFloor = Objects.requireNonNull(bedrockFloor, "bedrockFloor");
        this.bedrockCeiling = Objects.requireNonNull(bedrockCeiling, "bedrockCeiling");
    }

    private static boolean[] allTrue(int length) {
        boolean[] values = new boolean[length];
        Arrays.fill(values, true);

        return values;
    }

    /**
     * Returns the cave carver.
     *
     * @return the carver settings
     */
    public Carver caves() {
        return this.caves;
    }

    /**
     * Returns the ravine carver.
     *
     * @return the carver settings
     */
    public Carver ravines() {
        return this.ravines;
    }

    /** Returns the bedrock floor. */
    public BedrockFloor bedrockFloor() {
        return this.bedrockFloor;
    }

    /** Returns the bedrock ceiling of vanilla Nether generators. */
    public BedrockFloor bedrockCeiling() {
        return this.bedrockCeiling;
    }

    /**
     * Tests whether the vanilla cave and ravine carvers carve at a height.
     *
     * @return {@code false} where carving is switched off
     */
    public boolean isCarvingAllowed(int y) {
        return this.carvingAllowed[Math.clamp(y - this.minY, 0, this.carvingAllowed.length - 1)];
    }

    /**
     * Returns the Y below which carvers fill carved space with the cave fluid instead of air.
     *
     * @return the lava level
     */
    public int lavaLevel() {
        return this.lavaLevel;
    }

    /**
     * Returns the sea level underground generation assumes, for example for aquifers. It does not
     * change {@code World#getSeaLevel()}.
     */
    public int seaLevel() {
        return this.seaLevel;
    }

    private @Nullable IBlockState configuredFluid(int y) {
        return this.caveFluids[Math.clamp(y - this.minY, 0, this.caveFluids.length - 1)];
    }

    /**
     * Returns the block that fills carved space below the lava level at a height.
     *
     * @return the configured cave fluid, or lava when none is configured there
     */
    public IBlockState caveFluid(int y) {
        IBlockState fluid = this.configuredFluid(y);

        return fluid != null ? fluid : Blocks.LAVA.getDefaultState();
    }

    /**
     * Returns the block a carver fills below the lava level at a height: the configured cave fluid, or the
     * carver's own lava when none is configured there, so carvers that place flowing lava keep doing so.
     *
     * @param carverDefault the state the carver places by default
     * @return the state to place
     */
    public IBlockState caveFluidOr(IBlockState carverDefault, int y) {
        IBlockState fluid = this.configuredFluid(y);

        return fluid != null ? fluid : Objects.requireNonNull(carverDefault, "carverDefault");
    }

    /**
     * Tests whether a cave fluid is configured at a height.
     *
     * @return {@code true} if carvers place a configured block there instead of their own lava
     */
    public boolean hasCaveFluid(int y) {
        return this.configuredFluid(y) != null;
    }

    /**
     * Tests whether a vanilla feature generates.
     *
     * @return {@code false} if it is switched off
     */
    public boolean isEnabled(VanillaFeature feature) {
        return !this.disabledFeatures.contains(feature);
    }

    /** Returns the features that are switched off. */
    public Set<VanillaFeature> disabledFeatures() {
        return this.disabledFeatures;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof UndergroundSettings that
            && this.lavaLevel == that.lavaLevel
            && this.seaLevel == that.seaLevel
            && this.minY == that.minY
            && Arrays.equals(this.caveFluids, that.caveFluids)
            && Arrays.equals(this.carvingAllowed, that.carvingAllowed)
            && this.disabledFeatures.equals(that.disabledFeatures)
            && this.caves.equals(that.caves)
            && this.ravines.equals(that.ravines)
            && this.bedrockFloor.equals(that.bedrockFloor)
            && this.bedrockCeiling.equals(that.bedrockCeiling);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
            this.lavaLevel,
            this.seaLevel,
            this.minY,
            Arrays.hashCode(this.caveFluids),
            Arrays.hashCode(this.carvingAllowed),
            this.disabledFeatures,
            this.caves,
            this.ravines,
            this.bedrockFloor,
            this.bedrockCeiling
        );
    }

    @Override
    public String toString() {
        long distinct = Arrays.stream(this.caveFluids).distinct().count();
        IBlockState first = this.caveFluids[0];
        String fluids = distinct == 1 ? (first != null ? first.toString() : "carver default") : distinct + " by height";

        return "UndergroundSettings[lavaLevel="
            + this.lavaLevel
            + ", seaLevel="
            + this.seaLevel
            + ", caveFluid="
            + fluids
            + ", disabled="
            + this.disabledFeatures
            + ", caves="
            + this.caves
            + ", ravines="
            + this.ravines
            + ", bedrockFloor="
            + this.bedrockFloor
            + ", bedrockCeiling="
            + this.bedrockCeiling
            + "]";
    }
}
