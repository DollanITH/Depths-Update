package sayys.ccapi.api.policy;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import net.minecraft.util.ResourceLocation;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.underground.SpringHeight;
import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.api.underground.VanillaOre;
import sayys.ccapi.api.util.BlockSpec;
import sayys.ccapi.platform.registry.Registries;

/**
 * Registry of policy keys, with the keys of Caves &amp; Cliffs API.
 *
 * <p>Register your own during mod loading, at the latest in post-initialization. Configuration files can set only
 * registered keys; {@code config/ccapi/example.cfg} lists them all.</p>
 */
public final class PolicyKeys {
    private static final Map<VanillaFeature, PolicyKey<Boolean>> FEATURES = new EnumMap<>(VanillaFeature.class);

    /**
     * Below this Y, carvers fill carved space with the cave fluid instead of air. {@code auto}: -54 in dimensions
     * with an extended height, vanilla's 11 otherwise.
     */
    public static final PolicyKey<OptionalInt> LAVA_LEVEL = register(
        PolicyKey.of(
            id("fluids/lava_level"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "Below this Y, carvers fill carved space with the cave fluid instead of air. auto: -54 in dimensions with an "
                + "extended height, vanilla's 11 otherwise."
        )
    );

    /** The sea level underground generation assumes, for example for aquifers. */
    public static final PolicyKey<Integer> SEA_LEVEL = register(
        PolicyKey.of(
            id("fluids/sea_level"),
            PolicyType.INTEGER,
            63,
            "Sea level assumed by underground generation, for example by aquifers. It does not change the sea level of "
                + "terrain generation."
        )
    );

    /** The block filling carved space below the lava level; empty for the lava each carver places by default. */
    public static final PolicyKey<Optional<BlockSpec>> CAVE_FLUID = register(
        PolicyKey.ranged(
            id("fluids/cave_fluid"),
            PolicyType.OPTIONAL_BLOCK,
            Optional.empty(),
            "Block that fills carved space below the lava level, as modid:name or modid:name:meta. Empty: the lava each "
                + "carver places by default. minecraft:air leaves the space empty."
        )
    );

    /**
     * Whether a dimension uses {@link #MIN_Y} to {@link #MAX_Y} instead of its vanilla height. The layout, vanilla
     * included, is locked into the world save the first time the dimension loads.
     */
    public static final PolicyKey<Boolean> HEIGHT_EXTENDED = register(
        PolicyKey.of(
            id("height/extended"),
            PolicyType.BOOLEAN,
            false,
            "Whether the dimension uses min_y to max_y instead of its vanilla height. The height, vanilla included, is "
                + "locked into the world save (data/ccapi_heights.dat) the first time the dimension loads; later changes "
                + "affect new worlds only. A world from before Caves & Cliffs API takes this setting at its first load."
        )
    );

    /** The lowest Y of an extended dimension. */
    public static final PolicyKey<Integer> MIN_Y = register(
        PolicyKey.of(
            id("height/min_y"),
            PolicyType.INTEGER,
            -64,
            "Lowest Y of an extended dimension, rounded down to a multiple of 16. From -256 to 0."
        )
    );

    /** The first Y above an extended dimension. */
    public static final PolicyKey<Integer> MAX_Y = register(
        PolicyKey.of(
            id("height/max_y"),
            PolicyType.INTEGER,
            320,
            "First Y above an extended dimension (exclusive), rounded up to a multiple of 16. The height has to contain "
                + "0..256 and span at most 512 blocks."
        )
    );

    /** The logical height of an extended dimension, counted from its lowest Y. */
    public static final PolicyKey<OptionalInt> LOGICAL_HEIGHT = register(
        PolicyKey.of(
            id("height/logical_height"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "Height counted from min_y that limits portals and random teleports. auto: the full height, except that the "
                + "Nether keeps its logical top at y = 128."
        )
    );

    /** Below this Y, entities take void damage. */
    public static final PolicyKey<Integer> VOID_DAMAGE_LEVEL = register(
        PolicyKey.of(
            id("height/void_damage_level"),
            PolicyType.INTEGER,
            -128,
            "Below this Y, entities take void damage. Not locked into the world save."
        )
    );

    /** How chunks of generators other than the vanilla Overworld one are completed below {@code y = 0}. */
    public static final PolicyKey<DepthFill.Mode> DEPTH_FILL = register(
        PolicyKey.of(
            id("height/depth_fill"),
            PolicyType.enumType(DepthFill.Mode.class),
            DepthFill.Mode.EXTEND,
            "How chunks of generators other than the vanilla Overworld generator are completed below y = 0 in an "
                + "extended dimension. NONE leaves the range empty. EXTEND fills it down to the world floor and carves "
                + "caves into it; columns empty near y = 0, as in void or sky worlds, are never filled. Affects new "
                + "chunks only."
        )
    );

    /** The block {@link DepthFill.Mode#EXTEND} fills columns of other blocks than stone with. */
    public static final PolicyKey<Optional<BlockSpec>> DEPTH_FILL_BLOCK = register(
        PolicyKey.of(
            id("height/depth_fill_block"),
            PolicyType.OPTIONAL_BLOCK,
            Optional.empty(),
            "Block that EXTEND fills columns with whose base block is not stone. Empty: each column's own base block. "
                + "Stone columns get the stone types of registered primer processors."
        )
    );

    /** One chunk in this many starts cave tunnels. */
    public static final PolicyKey<Integer> CAVES_CHANCE = register(
        PolicyKey.of(
            id("carvers/caves/chance"),
            PolicyType.INTEGER,
            7,
            "One chunk in this many starts cave tunnels. Vanilla: 7."
        )
    );

    /** The most tunnels a chunk starts. */
    public static final PolicyKey<Integer> CAVES_MAX_TUNNELS = register(
        PolicyKey.of(
            id("carvers/caves/max_tunnels"),
            PolicyType.INTEGER,
            15,
            "The most tunnels a chunk starts; most chunks start far fewer. Vanilla: 15."
        )
    );

    /** The lowest Y caves start at. */
    public static final PolicyKey<OptionalInt> CAVES_MIN_Y = register(
        PolicyKey.of(
            id("carvers/caves/min_y"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "The lowest Y caves start at; lower starts are rarer. auto: 8 above the bottom of extended dimensions, 0 "
                + "otherwise."
        )
    );

    /** Caves start below this Y. */
    public static final PolicyKey<OptionalInt> CAVES_MAX_Y = register(
        PolicyKey.of(
            id("carvers/caves/max_y"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "Caves start below this Y. auto: 180, at most 8 below the top, in extended dimensions, vanilla's 128 "
                + "otherwise."
        )
    );

    /** One cave start in this many begins with a room. */
    public static final PolicyKey<Integer> CAVES_ROOM_CHANCE = register(
        PolicyKey.of(
            id("carvers/caves/room_chance"),
            PolicyType.INTEGER,
            4,
            "One cave start in this many begins with a room. Vanilla: 4."
        )
    );

    /** Scales the width of cave tunnels and rooms. */
    public static final PolicyKey<Double> CAVES_RADIUS_MULTIPLIER = register(
        PolicyKey.of(
            id("carvers/caves/radius_multiplier"),
            PolicyType.DECIMAL,
            1.0,
            "Scales the width of cave tunnels and rooms. Vanilla: 1.0."
        )
    );

    /** One chunk in this many starts a ravine. */
    public static final PolicyKey<Integer> RAVINES_CHANCE = register(
        PolicyKey.of(
            id("carvers/ravines/chance"),
            PolicyType.INTEGER,
            50,
            "One chunk in this many starts a ravine. Vanilla: 50."
        )
    );

    /** The lowest Y ravines start at. */
    public static final PolicyKey<Integer> RAVINES_MIN_Y = register(
        PolicyKey.of(
            id("carvers/ravines/min_y"),
            PolicyType.INTEGER,
            20,
            "The lowest Y ravines start at; lower starts are rarer. Vanilla: 20."
        )
    );

    /** Ravines start below this Y. */
    public static final PolicyKey<Integer> RAVINES_MAX_Y = register(
        PolicyKey.of(id("carvers/ravines/max_y"), PolicyType.INTEGER, 68, "Ravines start below this Y. Vanilla: 68.")
    );

    /** Scales the width of ravines. */
    public static final PolicyKey<Double> RAVINES_RADIUS_MULTIPLIER = register(
        PolicyKey.of(
            id("carvers/ravines/radius_multiplier"),
            PolicyType.DECIMAL,
            1.0,
            "Scales the width of ravines. Vanilla: 1.0."
        )
    );

    /** Whether the vanilla cave and ravine carvers carve at a height. */
    public static final PolicyKey<Boolean> CARVING_ALLOWED = register(
        PolicyKey.ranged(
            id("carvers/allowed"),
            PolicyType.BOOLEAN,
            true,
            "Whether the vanilla cave and ravine carvers carve at a height. Set height ranges to false to keep them "
                + "out, for example -64..0=false."
        )
    );

    /** The number of layers the bedrock floor is spread over. */
    public static final PolicyKey<Integer> BEDROCK_FLOOR_LAYERS = register(
        PolicyKey.of(
            id("bedrock/floor_layers"),
            PolicyType.INTEGER,
            5,
            "Layers the bedrock floor is spread over, from 0 (no floor) to 16: in extended dimensions, and in "
                + "Overworlds and Nethers of vanilla generators at vanilla height. Vanilla: 5."
        )
    );

    /** Whether the bedrock floor is flat. */
    public static final PolicyKey<Boolean> BEDROCK_FLOOR_FLAT = register(
        PolicyKey.of(
            id("bedrock/flat"),
            PolicyType.BOOLEAN,
            false,
            "Whether the bedrock floor fills all its layers instead of thinning out upwards."
        )
    );

    /** The number of layers of the Nether's bedrock ceiling. */
    public static final PolicyKey<Integer> BEDROCK_CEILING_LAYERS = register(
        PolicyKey.of(
            id("bedrock/ceiling_layers"),
            PolicyType.INTEGER,
            5,
            "Layers the bedrock ceiling at y = 127 of vanilla Nether generators is spread over, from 0 "
                + "(no ceiling) to 16. Vanilla: 5."
        )
    );

    /** Whether the Nether's bedrock ceiling is flat. */
    public static final PolicyKey<Boolean> BEDROCK_CEILING_FLAT = register(
        PolicyKey.of(
            id("bedrock/ceiling_flat"),
            PolicyType.BOOLEAN,
            false,
            "Whether the bedrock ceiling of vanilla Nether generators fills all its layers instead "
                + "of thinning out downwards."
        )
    );

    /** One chunk in this many tries a water lake; {@code auto} for the world's generator settings. */
    public static final PolicyKey<OptionalInt> LAKES_CHANCE = register(
        PolicyKey.of(
            id("lakes/chance"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "One chunk in this many tries a water lake. auto: the world's generator settings, vanilla "
                + "4. Vanilla's Overworld generator only."
        )
    );

    /** The lowest Y water lakes are tried at. */
    public static final PolicyKey<Integer> LAKES_MIN_Y = register(
        PolicyKey.of(
            id("lakes/min_y"),
            PolicyType.INTEGER,
            0,
            "The lowest Y water lakes are tried at. Vanilla: 0, also in extended dimensions."
        )
    );

    /** Water lakes are tried below this Y. */
    public static final PolicyKey<Integer> LAKES_MAX_Y = register(
        PolicyKey.of(id("lakes/max_y"), PolicyType.INTEGER, 256, "Water lakes are tried below this Y. Vanilla: 256.")
    );

    /** How many water springs vanilla's biome decorator tries per chunk; {@code auto} for 1.12.2's 50. */
    public static final PolicyKey<OptionalInt> SPRINGS_WATER_COUNT = register(
        PolicyKey.of(
            id("springs/water/count"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "How many water springs vanilla's biome decorator tries per chunk. auto: "
                + "1.12.2's 50. Modern vanilla: 25."
        )
    );

    /** The lowest Y water springs are tried at. */
    public static final PolicyKey<Integer> SPRINGS_WATER_MIN_Y = register(
        PolicyKey.of(
            id("springs/water/min_y"),
            PolicyType.INTEGER,
            0,
            "The lowest Y water springs are tried at. Vanilla: 0, also in extended dimensions; modern vanilla: the bottom."
        )
    );

    /** Water springs are tried below this Y. */
    public static final PolicyKey<Integer> SPRINGS_WATER_MAX_Y = register(
        PolicyKey.of(
            id("springs/water/max_y"),
            PolicyType.INTEGER,
            256,
            "Water springs are tried below this Y. Vanilla: 256; modern vanilla: 193."
        )
    );

    /** How the heights of water springs are drawn. */
    public static final PolicyKey<SpringHeight> SPRINGS_WATER_HEIGHT = register(
        PolicyKey.of(
            id("springs/water/height"),
            PolicyType.enumType(SpringHeight.class),
            SpringHeight.CLASSIC_WATER,
            "How the heights of water springs are drawn: "
                + "CLASSIC_WATER (1.12.2), CLASSIC_LAVA, UNIFORM (modern vanilla) or VERY_BIASED_TO_BOTTOM."
        )
    );

    /** How many lava springs vanilla's biome decorator tries per chunk; {@code auto} for 1.12.2's 20. */
    public static final PolicyKey<OptionalInt> SPRINGS_LAVA_COUNT = register(
        PolicyKey.of(
            id("springs/lava/count"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "How many lava springs vanilla's biome decorator tries per chunk. auto: "
                + "1.12.2's 20. Modern vanilla: 20."
        )
    );

    /** The lowest Y lava springs are tried at. */
    public static final PolicyKey<Integer> SPRINGS_LAVA_MIN_Y = register(
        PolicyKey.of(
            id("springs/lava/min_y"),
            PolicyType.INTEGER,
            0,
            "The lowest Y lava springs are tried at. Vanilla: 0, also in extended dimensions; modern vanilla: the bottom."
        )
    );

    /** Lava springs are tried below this Y. */
    public static final PolicyKey<Integer> SPRINGS_LAVA_MAX_Y = register(
        PolicyKey.of(
            id("springs/lava/max_y"),
            PolicyType.INTEGER,
            256,
            "Lava springs are tried below this Y. Vanilla: 256; modern vanilla: 8 below the top of the world."
        )
    );

    /** How the heights of lava springs are drawn. */
    public static final PolicyKey<SpringHeight> SPRINGS_LAVA_HEIGHT = register(
        PolicyKey.of(
            id("springs/lava/height"),
            PolicyType.enumType(SpringHeight.class),
            SpringHeight.CLASSIC_LAVA,
            "How the heights of lava springs are drawn: "
                + "CLASSIC_LAVA (1.12.2), CLASSIC_WATER, UNIFORM or VERY_BIASED_TO_BOTTOM (modern vanilla)."
        )
    );

    /** Vanilla's lava lake rarity; {@code auto} for the world's generator settings. */
    public static final PolicyKey<OptionalInt> LAVA_LAKES_RARITY = register(
        PolicyKey.of(
            id("lava_lakes/rarity"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "Vanilla's lava lake rarity, at least 10: a lava lake is tried in one chunk of rarity / 10, and kept above "
                + "the sea level only in one of lava_lakes/surface_chance. auto: the world's generator settings, vanilla "
                + "80. Vanilla's Overworld generator only."
        )
    );

    /** One lava lake in this many tried above the sea level is kept; {@code auto} for vanilla's rarity / 8. */
    public static final PolicyKey<OptionalInt> LAVA_LAKES_SURFACE_CHANCE = register(
        PolicyKey.of(
            id("lava_lakes/surface_chance"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "One lava lake in this many tried above the sea level is kept, at "
                + "least 1. auto: vanilla's rarity / 8. Vanilla's Overworld generator only."
        )
    );

    /** The lowest Y lava lakes are tried at. */
    public static final PolicyKey<Integer> LAVA_LAKES_MIN_Y = register(
        PolicyKey.of(
            id("lava_lakes/min_y"),
            PolicyType.INTEGER,
            0,
            "The lowest Y lava lakes are tried at; lower heights are likelier, as in vanilla. Vanilla: 0."
        )
    );

    /** Lava lakes are tried below this Y. */
    public static final PolicyKey<Integer> LAVA_LAKES_MAX_Y = register(
        PolicyKey.of(
            id("lava_lakes/max_y"),
            PolicyType.INTEGER,
            256,
            "Lava lakes are tried below this Y, at least 9 above min_y. Vanilla: 256."
        )
    );

    /** Dungeon attempts per chunk; {@code auto} for the world's generator settings. */
    public static final PolicyKey<OptionalInt> DUNGEONS_COUNT = register(
        PolicyKey.of(
            id("dungeons/count"),
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "Dungeon attempts per chunk. auto: the world's generator settings, vanilla 8. Vanilla's "
                + "Overworld generator only."
        )
    );

    /** The lowest Y dungeons are tried at. */
    public static final PolicyKey<Integer> DUNGEONS_MIN_Y = register(
        PolicyKey.of(
            id("dungeons/min_y"),
            PolicyType.INTEGER,
            0,
            "The lowest Y dungeons are tried at. Vanilla: 0, also in extended dimensions."
        )
    );

    /** Dungeons are tried below this Y. */
    public static final PolicyKey<Integer> DUNGEONS_MAX_Y = register(
        PolicyKey.of(id("dungeons/max_y"), PolicyType.INTEGER, 256, "Dungeons are tried below this Y. Vanilla: 256.")
    );

    /** Whether the underground density registered for a dimension carves. */
    public static final PolicyKey<Boolean> UNDERGROUND_DENSITY_ENABLED = register(
        PolicyKey.of(
            id("underground_density/enabled"),
            PolicyType.BOOLEAN,
            true,
            "Whether the density functions mods registered for a dimension carve new chunks. Each "
                + "registration also has a switch of its own, named after it."
        )
    );

    /** Whether a dimension's registered aquifer fills its carved space. */
    public static final PolicyKey<Boolean> UNDERGROUND_DENSITY_AQUIFERS = register(
        PolicyKey.of(
            id("underground_density/aquifers"),
            PolicyType.BOOLEAN,
            true,
            "Whether the aquifer a mod registered for a dimension fills the space its density carves "
                + "with water and lava. false fills it as 1.12.2's carvers do: the cave fluid below the lava level, air "
                + "above."
        )
    );

    /** Whether a dimension's aquifer also decides what 1.12.2's cave and ravine carvers leave behind. */
    public static final PolicyKey<Boolean> UNDERGROUND_DENSITY_CARVER_AQUIFERS = register(
        PolicyKey.of(
            id("underground_density/carver_aquifers"),
            PolicyType.BOOLEAN,
            true,
            "Whether the aquifer a mod registered for a dimension also fills the tunnels and ravines of 1.12.2's carvers, "
                + "leaving rock where it keeps water apart, as modern vanilla's carvers do. Applies only while aquifers is "
                + "true."
        )
    );

    /** Whether the cave biomes registered for a dimension generate. */
    public static final PolicyKey<Boolean> CAVE_BIOMES_ENABLED = register(
        PolicyKey.of(
            id("cave_biomes/enabled"),
            PolicyType.BOOLEAN,
            true,
            "Whether the cave biomes mods registered for a dimension generate in new chunks. Each "
                + "registered cave biome also has a switch of its own, named after it."
        )
    );

    private static final Map<VanillaOre, Map<VanillaOre.Property, PolicyKey<OptionalInt>>> ORES = new EnumMap<>(
        VanillaOre.class
    );

    static {
        for (VanillaOre ore : VanillaOre.values()) {
            Map<VanillaOre.Property, PolicyKey<OptionalInt>> keys = new EnumMap<>(VanillaOre.Property.class);

            for (VanillaOre.Property property : ore.properties()) {
                keys.put(
                    property,
                    register(
                        PolicyKey.of(
                            id("ores/" + ore.key() + "/" + property.key()),
                            PolicyType.AUTO_INTEGER,
                            OptionalInt.empty(),
                            "The "
                                + property.key().replace('_', ' ')
                                + " of vanilla's "
                                + ore.key()
                                + (ore.ordinal() < VanillaOre.COAL.ordinal() ? " blobs" : " ore")
                                + ". auto: the world's generator settings. Applies wherever biomes decorate with "
                                + "vanilla's BiomeDecorator."
                        )
                    )
                );
            }

            ORES.put(ore, keys);
        }
    }

    static {
        for (VanillaFeature feature : VanillaFeature.values()) {
            FEATURES.put(
                feature,
                register(
                    PolicyKey.of(
                        id("features/" + feature.name().toLowerCase(Locale.ROOT)),
                        PolicyType.BOOLEAN,
                        true,
                        "Vanilla's "
                            + feature.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                            + ": true generates them, false switches them off."
                    )
                )
            );
        }
    }

    private PolicyKeys() {}

    private static ResourceLocation id(String path) {
        return new ResourceLocation(CCAPI.MOD_ID, path);
    }

    /** Returns the key switching a vanilla feature on or off. */
    public static PolicyKey<Boolean> feature(VanillaFeature feature) {
        return FEATURES.get(Objects.requireNonNull(feature, "feature"));
    }

    /**
     * Returns the key of a number of a vanilla ore.
     *
     * @param property the number, one of {@link VanillaOre#properties()}
     * @throws IllegalArgumentException if the ore has no such number
     */
    public static PolicyKey<OptionalInt> ore(VanillaOre ore, VanillaOre.Property property) {
        PolicyKey<OptionalInt> key = ORES.get(Objects.requireNonNull(ore, "ore")).get(property);

        if (key == null) {
            throw new IllegalArgumentException(ore + " has no " + property);
        }

        return key;
    }

    /**
     * Whether features registered with {@link sayys.ccapi.api.placement.FeatureReach#REGION} generate over the 3x3
     * chunks around a chunk once those exist, as modern vanilla's; off, they generate in 1.12.2's population over 2x2
     * chunks, made smaller or moved where they would reach further.
     */
    public static final PolicyKey<Boolean> REGION_FEATURES = register(
        PolicyKey.of(
            id("placement/region_features"),
            PolicyType.BOOLEAN,
            true,
            "Whether large features registered for it generate over the 3x3 chunks around a chunk once those exist, as "
                + "modern vanilla's. false: in 1.12.2's population over 2x2 chunks, made smaller or moved where they would "
                + "reach further. Applies to chunks generated afterwards."
        )
    );

    /**
     * Returns the key switching a feature registered for placement on or off,
     * {@code ccapi:placement/<namespace>/ <path>}. Registering the feature registers the key.
     *
     * @param featureId the id of the placed feature
     */
    public static PolicyKey<Boolean> placement(ResourceLocation featureId) {
        ResourceLocation id = id("placement/" + featureId.getNamespace() + "/" + featureId.getPath());
        PolicyKey<Boolean> existing = Registries.POLICY_KEYS.get(id, PolicyType.BOOLEAN);

        if (existing != null) {
            return existing;
        }

        return PolicyKey.of(id, PolicyType.BOOLEAN, true, "Whether the placed feature " + featureId + " generates.");
    }

    /**
     * Returns the key setting how many times a placed feature is tried per chunk,
     * {@code ccapi:placement/ <namespace>/<path>/count}: the count of its first {@code CountPlacement}, or {@code auto}
     * for the registered one. Registering a feature with a count registers the key.
     *
     * @param featureId the id of the placed feature
     */
    public static PolicyKey<OptionalInt> placementCount(ResourceLocation featureId) {
        return derived(
            "placement/" + featureId.getNamespace() + "/" + featureId.getPath() + "/count",
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "How many times the placed feature "
                + featureId
                + " is tried per chunk, at least 0. auto: "
                + "as registered."
        );
    }

    /**
     * Returns the key setting how rarely a placed feature is tried, {@code ccapi:placement/<namespace>/<path>/rarity}:
     * once on average in that many chunks, the chance of its first {@code RarityFilter}, or {@code auto} for the
     * registered one. Registering a feature with a rarity filter registers the key.
     *
     * @param featureId the id of the placed feature
     */
    public static PolicyKey<OptionalInt> placementRarity(ResourceLocation featureId) {
        return derived(
            "placement/" + featureId.getNamespace() + "/" + featureId.getPath() + "/rarity",
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "Once in how many chunks on average the placed feature "
                + featureId
                + " is tried, at least 1. "
                + "auto: as registered."
        );
    }

    /**
     * Returns the key setting the lowest Y of a placed feature's height range,
     * {@code ccapi:placement/<namespace>/ <path>/min_y}, or {@code auto} for the registered one. The range keeps its
     * distribution. Registering a feature with a height range registers the key.
     *
     * @param featureId the id of the placed feature
     */
    public static PolicyKey<OptionalInt> placementMinY(ResourceLocation featureId) {
        return derived(
            "placement/" + featureId.getNamespace() + "/" + featureId.getPath() + "/min_y",
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "The lowest Y the placed feature "
                + featureId
                + " is tried at; its distribution keeps its "
                + "shape. auto: as registered."
        );
    }

    /**
     * Returns the key setting the highest Y of a placed feature's height range,
     * {@code ccapi:placement/<namespace>/ <path>/max_y}, or {@code auto} for the registered one.
     *
     * @param featureId the id of the placed feature
     */
    public static PolicyKey<OptionalInt> placementMaxY(ResourceLocation featureId) {
        return derived(
            "placement/" + featureId.getNamespace() + "/" + featureId.getPath() + "/max_y",
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "The highest Y the placed feature " + featureId + " is tried at. auto: as registered."
        );
    }

    /**
     * Returns the key switching a registered carver on or off, {@code ccapi:carvers/<namespace>/<path>/enabled}.
     * Registering the carver registers the key.
     */
    public static PolicyKey<Boolean> carverEnabled(ResourceLocation carverId) {
        return derived(
            carverPath(carverId) + "/enabled",
            PolicyType.BOOLEAN,
            true,
            "Whether the carver " + carverId + " carves."
        );
    }

    /**
     * Returns the key switching a registered primer processor on or off,
     * {@code ccapi:processors/<namespace>/<path>/enabled}. Registering the processor registers the key.
     */
    public static PolicyKey<Boolean> processorEnabled(ResourceLocation processorId) {
        return derived(
            registrationPath("processors", processorId) + "/enabled",
            PolicyType.BOOLEAN,
            true,
            "Whether the primer processor " + processorId + " runs on new chunks."
        );
    }

    /**
     * Returns the key switching a registered biome overlay on or off,
     * {@code ccapi:biome_overlays/<namespace>/<path>/enabled}. Registering the overlay registers the key.
     */
    public static PolicyKey<Boolean> biomeOverlayEnabled(ResourceLocation overlayId) {
        return derived(
            registrationPath("biome_overlays", overlayId) + "/enabled",
            PolicyType.BOOLEAN,
            true,
            "Whether the biome overlay " + overlayId + " changes the biomes of new chunks."
        );
    }

    /**
     * Returns the key switching a registered carving guard on or off,
     * {@code ccapi:carving_guards/<namespace>/<path>/enabled}. Registering the guard registers the key.
     */
    public static PolicyKey<Boolean> carvingGuardEnabled(ResourceLocation guardId) {
        return derived(
            registrationPath("carving_guards", guardId) + "/enabled",
            PolicyType.BOOLEAN,
            true,
            "Whether the carving guard " + guardId + " keeps carving clear of what it marks."
        );
    }

    /**
     * Returns the key setting the chance of a chunk to start a registered carver,
     * {@code ccapi:carvers/<namespace>/ <path>/probability}, or {@code auto} for the carver's own.
     */
    public static PolicyKey<OptionalDouble> carverProbability(ResourceLocation carverId) {
        return derived(
            carverPath(carverId) + "/probability",
            PolicyType.AUTO_DECIMAL,
            OptionalDouble.empty(),
            "The chance of a chunk to start the carver " + carverId + ", from 0 to 1. auto: the carver's own."
        );
    }

    /**
     * Returns the key setting the lowest Y a registered carver starts at,
     * {@code ccapi:carvers/<namespace>/<path>/ min_y}, or {@code auto} for the carver's own. The start heights keep
     * their distribution.
     */
    public static PolicyKey<OptionalInt> carverMinY(ResourceLocation carverId) {
        return derived(
            carverPath(carverId) + "/min_y",
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "The lowest Y the carver "
                + carverId
                + " starts at; its distribution keeps its shape. auto: the carver's "
                + "own."
        );
    }

    /**
     * Returns the key setting the highest Y a registered carver starts at,
     * {@code ccapi:carvers/<namespace>/<path>/ max_y}, or {@code auto} for the carver's own.
     */
    public static PolicyKey<OptionalInt> carverMaxY(ResourceLocation carverId) {
        return derived(
            carverPath(carverId) + "/max_y",
            PolicyType.AUTO_INTEGER,
            OptionalInt.empty(),
            "The highest Y the carver " + carverId + " starts at. auto: the carver's own."
        );
    }

    /**
     * Returns the key switching a registered material rule on or off,
     * {@code ccapi:materials/<namespace>/<path>/ enabled}. Registering the rule registers the key.
     */
    public static PolicyKey<Boolean> materialEnabled(ResourceLocation ruleId) {
        return derived(
            materialPath(ruleId),
            PolicyType.BOOLEAN,
            true,
            "Whether the material rule " + ruleId + " decides base stone."
        );
    }

    /**
     * Returns the key switching a material rule on or off, naming its stage in the comment players see. Used by
     * {@link MaterialRules#register} when it registers the key.
     *
     * @param stage the stage the rule runs in
     */
    public static PolicyKey<Boolean> materialEnabled(ResourceLocation ruleId, MaterialRules.Stage stage) {
        return derived(
            materialPath(ruleId),
            PolicyType.BOOLEAN,
            true,
            "Whether the material rule "
                + ruleId
                + " decides base stone. It runs in the stage "
                + stage.getName()
                + " (ore_veins, then cave_biomes, then strata)."
        );
    }

    private static String materialPath(ResourceLocation ruleId) {
        return "materials/" + ruleId.getNamespace() + "/" + ruleId.getPath() + "/enabled";
    }

    private static String carverPath(ResourceLocation carverId) {
        return "carvers/" + carverId.getNamespace() + "/" + carverId.getPath();
    }

    private static String registrationPath(String kind, ResourceLocation id) {
        return kind + "/" + id.getNamespace() + "/" + id.getPath();
    }

    /** The registered key of a path, or a new one for registration. */
    private static <T> PolicyKey<T> derived(String path, PolicyType<T> type, T defaultValue, String comment) {
        ResourceLocation id = id(path);
        PolicyKey<T> existing = Registries.POLICY_KEYS.get(id, type);

        return existing != null ? existing : PolicyKey.of(id, type, defaultValue, comment);
    }

    /**
     * Registers a key. Registering the same key again returns the registered one.
     *
     * @param <T> the value type
     * @throws IllegalArgumentException if another key with the same id is registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static <T> PolicyKey<T> register(PolicyKey<T> key) {
        return Registries.POLICY_KEYS.register(key);
    }

    /**
     * Returns a registered key.
     *
     * @return the key, or {@code null} if none is registered
     */
    public static @Nullable PolicyKey<?> get(ResourceLocation id) {
        return Registries.POLICY_KEYS.get(id);
    }

    /** Returns the registered keys, sorted by id. */
    public static Collection<PolicyKey<?>> registered() {
        return Registries.POLICY_KEYS.registered();
    }
}
