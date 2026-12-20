package sayys.ccapi.platform.underground;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.api.util.BlockSpec;
import sayys.ccapi.api.util.BlockStates;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.policy.PolicyManager;

/**
 * Builds the underground settings of worlds from their policies.
 */
public final class UndergroundManager {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final Map<UndergroundPolicy, UndergroundSettings> CACHE = Collections.synchronizedMap(
        new WeakHashMap<>()
    );
    /** Modern vanilla's cave carver runs from this many blocks above the bottom up to {@link #MODERN_CAVE_MAX_Y}. */
    private static final int MODERN_CAVE_MARGIN = 8;
    private static final int MODERN_CAVE_MAX_Y = 180;

    private UndergroundManager() {}

    /**
     * Returns the settings of a world.
     *
     * @param world the world, or {@code null} for the settings of a vanilla dimension
     * @return the settings
     */
    public static UndergroundSettings get(@Nullable World world) {
        if (world == null) {
            return UndergroundSettings.VANILLA;
        }

        UndergroundPolicy policy = PolicyManager.get(world);

        return CACHE.computeIfAbsent(
            policy,
            ignored -> build(
                policy,
                world.provider.getDimension(),
                HeightManager.get(world),
                HeightManager.isExtended(world)
            )
        );
    }

    /**
     * Returns the settings of a dimension: those of its loaded server world, otherwise settings resolved for the
     * height its configuration requests.
     *
     * @param dimensionId the dimension id
     * @return the settings
     */
    public static UndergroundSettings get(int dimensionId) {
        UndergroundPolicy policy = PolicyManager.get(dimensionId);

        return CACHE.computeIfAbsent(
            policy,
            ignored -> build(policy, dimensionId, HeightManager.get(dimensionId), HeightManager.isExtended(dimensionId))
        );
    }

    /**
     * Returns a number that changes whenever settings may have changed, for caches.
     *
     * @return the version
     */
    public static int version() {
        return PolicyManager.version();
    }

    private static UndergroundSettings build(
        UndergroundPolicy policy,
        int dimensionId,
        HeightContext height,
        boolean extended
    ) {
        OptionalInt configuredLavaLevel = policy.get(PolicyKeys.LAVA_LEVEL);
        int lavaLevel = configuredLavaLevel.orElse(
            extended ? UndergroundSettings.DEFAULT_LAVA_LEVEL : UndergroundSettings.VANILLA_LAVA_LEVEL
        );
        IBlockState[] fluids = new IBlockState[height.height()];
        Map<BlockSpec, Optional<IBlockState>> states = new HashMap<>();

        for (int i = 0; i < fluids.length; i++) {
            Optional<BlockSpec> spec = policy.get(PolicyKeys.CAVE_FLUID, height.minY() + i);
            fluids[i] = spec.flatMap(value -> states.computeIfAbsent(value, key -> toState(key, dimensionId)))
                .orElse(null);
        }

        Set<VanillaFeature> disabled = EnumSet.noneOf(VanillaFeature.class);

        for (VanillaFeature feature : VanillaFeature.values()) {
            if (!policy.get(PolicyKeys.feature(feature))) {
                disabled.add(feature);
            }
        }

        boolean[] carvingAllowed = new boolean[height.height()];

        for (int i = 0; i < carvingAllowed.length; i++) {
            carvingAllowed[i] = policy.get(PolicyKeys.CARVING_ALLOWED, height.minY() + i);
        }

        UndergroundSettings settings = new UndergroundSettings(
            lavaLevel,
            policy.get(PolicyKeys.SEA_LEVEL),
            height.minY(),
            fluids,
            carvingAllowed,
            disabled,
            caves(policy, dimensionId, height, extended),
            ravines(policy, dimensionId),
            bedrockFloor(policy, PolicyKeys.BEDROCK_FLOOR_LAYERS, PolicyKeys.BEDROCK_FLOOR_FLAT, dimensionId),
            bedrockFloor(policy, PolicyKeys.BEDROCK_CEILING_LAYERS, PolicyKeys.BEDROCK_CEILING_FLAT, dimensionId)
        );
        LOGGER.info("Underground settings of dimension {}: {}", dimensionId, settings);

        return settings;
    }

    private static UndergroundSettings.Carver caves(
        UndergroundPolicy policy,
        int dimensionId,
        HeightContext height,
        boolean extended
    ) {
        OptionalInt minY = policy.get(PolicyKeys.CAVES_MIN_Y);
        OptionalInt maxY = policy.get(PolicyKeys.CAVES_MAX_Y);
        int chance = policy.get(PolicyKeys.CAVES_CHANCE);
        int maxTunnels = policy.get(PolicyKeys.CAVES_MAX_TUNNELS);
        int roomChance = policy.get(PolicyKeys.CAVES_ROOM_CHANCE);
        double radius = policy.get(PolicyKeys.CAVES_RADIUS_MULTIPLIER);
        int autoMinY = extended ? height.minY() + MODERN_CAVE_MARGIN : 0;
        int autoMaxY = extended
            ? Math.min(MODERN_CAVE_MAX_Y, height.minY() + height.height() - MODERN_CAVE_MARGIN)
            : UndergroundSettings.Carver.VANILLA_CAVES.maxY();
        boolean vanilla = minY.isEmpty()
            && maxY.isEmpty()
            && chance == PolicyKeys.CAVES_CHANCE.defaultValue()
            && maxTunnels == PolicyKeys.CAVES_MAX_TUNNELS.defaultValue()
            && roomChance == PolicyKeys.CAVES_ROOM_CHANCE.defaultValue()
            && radius == PolicyKeys.CAVES_RADIUS_MULTIPLIER.defaultValue();

        try {
            return new UndergroundSettings.Carver(
                chance,
                maxTunnels,
                minY.orElse(autoMinY),
                maxY.orElse(autoMaxY),
                roomChance,
                radius,
                vanilla
            );
        } catch (IllegalArgumentException e) {
            LOGGER.error("Ignoring the cave carver settings of dimension {}: {}", dimensionId, e.getMessage());

            return new UndergroundSettings.Carver(
                PolicyKeys.CAVES_CHANCE.defaultValue(),
                PolicyKeys.CAVES_MAX_TUNNELS.defaultValue(),
                autoMinY,
                autoMaxY,
                PolicyKeys.CAVES_ROOM_CHANCE.defaultValue(),
                1.0,
                true
            );
        }
    }

    private static UndergroundSettings.Carver ravines(UndergroundPolicy policy, int dimensionId) {
        int chance = policy.get(PolicyKeys.RAVINES_CHANCE);
        int minY = policy.get(PolicyKeys.RAVINES_MIN_Y);
        int maxY = policy.get(PolicyKeys.RAVINES_MAX_Y);
        double radius = policy.get(PolicyKeys.RAVINES_RADIUS_MULTIPLIER);
        UndergroundSettings.Carver vanilla = UndergroundSettings.Carver.VANILLA_RAVINES;
        boolean isVanilla = chance == vanilla.chance()
            && minY == vanilla.minY()
            && maxY == vanilla.maxY()
            && radius == vanilla.radiusMultiplier();

        try {
            return new UndergroundSettings.Carver(chance, 1, minY, maxY, 1, radius, isVanilla);
        } catch (IllegalArgumentException e) {
            LOGGER.error("Ignoring the ravine carver settings of dimension {}: {}", dimensionId, e.getMessage());

            return vanilla;
        }
    }

    private static UndergroundSettings.BedrockFloor bedrockFloor(
        UndergroundPolicy policy,
        PolicyKey<Integer> layers,
        PolicyKey<Boolean> flat,
        int dimensionId
    ) {
        try {
            return new UndergroundSettings.BedrockFloor(policy.get(layers), policy.get(flat));
        } catch (IllegalArgumentException e) {
            LOGGER.error("Ignoring {} of dimension {}: {}", layers, dimensionId, e.getMessage());

            return UndergroundSettings.BedrockFloor.VANILLA;
        }
    }

    private static Optional<IBlockState> toState(BlockSpec spec, int dimensionId) {
        if (spec.name().equals("minecraft:air") || spec.name().equals("air")) {
            return Optional.of(Blocks.AIR.getDefaultState());
        }

        IBlockState state = BlockStates.parse(spec);

        if (state == null) {
            LOGGER.error("Unknown cave fluid {} for dimension {}, using lava", spec.name(), dimensionId);
        }

        return Optional.ofNullable(state);
    }
}
