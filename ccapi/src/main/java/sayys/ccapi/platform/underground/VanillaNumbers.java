package sayys.ccapi.platform.underground;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;

import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkGeneratorSettings;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.underground.VanillaOre;
import sayys.ccapi.api.underground.VanillaOre.Property;
import sayys.ccapi.platform.policy.PolicyManager;

/**
 * The numbers of vanilla lakes, dungeons and ores from the policy, applied to the generator settings vanilla reads
 * them from ({@link ChunkGeneratorSettings}). Settings left {@code auto} keep the world's own value, vanilla's or the
 * Customized world type's.
 */
public final class VanillaNumbers {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final Map<UndergroundPolicy, List<Consumer<ChunkGeneratorSettings.Factory>>> CACHE = Collections
        .synchronizedMap(new WeakHashMap<>());
    private static final Map<VanillaOre, Map<Property, ObjIntConsumer<ChunkGeneratorSettings.Factory>>> ORE_FIELDS = oreFields();

    private VanillaNumbers() {}

    /**
     * Sets the numbers the policy of a world overrides in a factory of generator settings.
     *
     * @param factory the factory, about to build the settings
     * @param world the world the settings generate
     */
    public static void apply(ChunkGeneratorSettings.Factory factory, World world) {
        UndergroundPolicy policy = PolicyManager.get(world);

        for (Consumer<ChunkGeneratorSettings.Factory> override : CACHE.computeIfAbsent(
            policy,
            ignored -> overrides(policy, world.provider.getDimension())
        )) {
            override.accept(factory);
        }
    }

    private static List<Consumer<ChunkGeneratorSettings.Factory>> overrides(UndergroundPolicy policy, int dimensionId) {
        List<Consumer<ChunkGeneratorSettings.Factory>> overrides = new ArrayList<>();

        set(
            policy,
            PolicyKeys.LAKES_CHANCE,
            1,
            dimensionId,
            overrides,
            (factory, value) -> factory.waterLakeChance = value
        );
        set(
            policy,
            PolicyKeys.LAVA_LAKES_RARITY,
            10,
            dimensionId,
            overrides,
            (factory, value) -> factory.lavaLakeChance = value
        );
        set(
            policy,
            PolicyKeys.DUNGEONS_COUNT,
            0,
            dimensionId,
            overrides,
            (factory, value) -> factory.dungeonChance = value
        );

        ORE_FIELDS.forEach((ore, fields) -> fields.forEach((property, field) -> {
            int minimum = property == Property.COUNT || property == Property.SIZE || property == Property.SPREAD
                ? 0
                : Integer.MIN_VALUE;
            set(policy, PolicyKeys.ore(ore, property), minimum, dimensionId, overrides, field);
        }));

        return List.copyOf(overrides);
    }

    private static void set(
        UndergroundPolicy policy,
        PolicyKey<OptionalInt> key,
        int minimum,
        int dimensionId,
        List<Consumer<ChunkGeneratorSettings.Factory>> overrides,
        ObjIntConsumer<ChunkGeneratorSettings.Factory> field
    ) {
        OptionalInt value = policy.get(key);

        if (value.isEmpty()) {
            return;
        }

        int number = value.getAsInt();

        if (number < minimum) {
            LOGGER.error(
                "Ignoring {}={} for dimension {}: it has to be at least {}",
                key,
                number,
                dimensionId,
                minimum
            );

            return;
        }

        overrides.add(factory -> field.accept(factory, number));
    }

    /**
     * Returns how rarely a lava lake tried above the sea level is kept: one in the policy's surface chance, or in
     * vanilla's.
     *
     * @param world the world
     * @param vanilla vanilla's one-in chance, the lava lake rarity / 8
     * @return the one-in chance, at least 1
     */
    public static int lavaLakeSurfaceChance(World world, int vanilla) {
        OptionalInt chance = PolicyManager.get(world).get(PolicyKeys.LAVA_LAKES_SURFACE_CHANCE);

        return chance.isPresent() ? Math.max(1, chance.getAsInt()) : vanilla;
    }

    /**
     * Returns the height range of a vanilla height draw {@code rand(bound)} after the policy, or {@code null} to keep
     * vanilla's.
     *
     * @param world the world
     * @param minKey the key of the lowest height
     * @param maxKey the key of the height the range ends below
     * @param margin how much larger than 0 the range has to be
     * @return {@code {min, range}}, or {@code null} for vanilla's draw
     */
    public static int[] heights(World world, PolicyKey<Integer> minKey, PolicyKey<Integer> maxKey, int margin) {
        UndergroundPolicy policy = PolicyManager.get(world);
        int min = policy.get(minKey);
        int max = policy.get(maxKey);

        if (min == minKey.defaultValue() && max == maxKey.defaultValue()) {
            return null;
        }

        if (max - min <= margin) {
            return null;
        }

        return new int[]{min, max - min};
    }

    private static Map<VanillaOre, Map<Property, ObjIntConsumer<ChunkGeneratorSettings.Factory>>> oreFields() {
        Map<VanillaOre, Map<Property, ObjIntConsumer<ChunkGeneratorSettings.Factory>>> fields = new EnumMap<>(
            VanillaOre.class
        );

        fields.put(
            VanillaOre.DIRT,
            ore(
                (f, v) -> f.dirtCount = v,
                (f, v) -> f.dirtSize = v,
                (f, v) -> f.dirtMinHeight = v,
                (f, v) -> f.dirtMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.GRAVEL,
            ore(
                (f, v) -> f.gravelCount = v,
                (f, v) -> f.gravelSize = v,
                (f, v) -> f.gravelMinHeight = v,
                (f, v) -> f.gravelMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.GRANITE,
            ore(
                (f, v) -> f.graniteCount = v,
                (f, v) -> f.graniteSize = v,
                (f, v) -> f.graniteMinHeight = v,
                (f, v) -> f.graniteMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.DIORITE,
            ore(
                (f, v) -> f.dioriteCount = v,
                (f, v) -> f.dioriteSize = v,
                (f, v) -> f.dioriteMinHeight = v,
                (f, v) -> f.dioriteMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.ANDESITE,
            ore(
                (f, v) -> f.andesiteCount = v,
                (f, v) -> f.andesiteSize = v,
                (f, v) -> f.andesiteMinHeight = v,
                (f, v) -> f.andesiteMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.COAL,
            ore(
                (f, v) -> f.coalCount = v,
                (f, v) -> f.coalSize = v,
                (f, v) -> f.coalMinHeight = v,
                (f, v) -> f.coalMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.IRON,
            ore(
                (f, v) -> f.ironCount = v,
                (f, v) -> f.ironSize = v,
                (f, v) -> f.ironMinHeight = v,
                (f, v) -> f.ironMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.GOLD,
            ore(
                (f, v) -> f.goldCount = v,
                (f, v) -> f.goldSize = v,
                (f, v) -> f.goldMinHeight = v,
                (f, v) -> f.goldMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.REDSTONE,
            ore(
                (f, v) -> f.redstoneCount = v,
                (f, v) -> f.redstoneSize = v,
                (f, v) -> f.redstoneMinHeight = v,
                (f, v) -> f.redstoneMaxHeight = v
            )
        );
        fields.put(
            VanillaOre.DIAMOND,
            ore(
                (f, v) -> f.diamondCount = v,
                (f, v) -> f.diamondSize = v,
                (f, v) -> f.diamondMinHeight = v,
                (f, v) -> f.diamondMaxHeight = v
            )
        );

        Map<Property, ObjIntConsumer<ChunkGeneratorSettings.Factory>> lapis = new EnumMap<>(Property.class);
        lapis.put(Property.COUNT, (f, v) -> f.lapisCount = v);
        lapis.put(Property.SIZE, (f, v) -> f.lapisSize = v);
        lapis.put(Property.CENTER_Y, (f, v) -> f.lapisCenterHeight = v);
        lapis.put(Property.SPREAD, (f, v) -> f.lapisSpread = v);
        fields.put(VanillaOre.LAPIS, lapis);

        return fields;
    }

    private static Map<Property, ObjIntConsumer<ChunkGeneratorSettings.Factory>> ore(
        ObjIntConsumer<ChunkGeneratorSettings.Factory> count,
        ObjIntConsumer<ChunkGeneratorSettings.Factory> size,
        ObjIntConsumer<ChunkGeneratorSettings.Factory> minY,
        ObjIntConsumer<ChunkGeneratorSettings.Factory> maxY
    ) {
        Map<Property, ObjIntConsumer<ChunkGeneratorSettings.Factory>> fields = new EnumMap<>(Property.class);
        fields.put(Property.COUNT, count);
        fields.put(Property.SIZE, size);
        fields.put(Property.MIN_Y, minY);
        fields.put(Property.MAX_Y, maxY);

        return fields;
    }
}
