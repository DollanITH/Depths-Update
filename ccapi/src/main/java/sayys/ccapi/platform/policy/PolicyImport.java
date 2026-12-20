package sayys.ccapi.platform.policy;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.api.util.BlockSpec;
import sayys.ccapi.core.DepthFillConfigParser;
import sayys.ccapi.core.HeightConfigParser;

/**
 * Imports settings from the categories of {@code ccapi.cfg} that the policy files replaced, once, when
 * {@code config/ccapi/} does not exist yet. Only values that differ from the defaults are imported.
 */
public final class PolicyImport {
    private static final String UNDERGROUND = "general.underground";
    private static final String PLACEMENT = "general.placement";
    private static final String HEIGHT = "general.height extension";

    private PolicyImport() {}

    /**
     * The imported values.
     *
     * @param global the values for {@code global.cfg}
     * @param dimensions the values for the dimension files
     */
    public record Imported(PolicyValues global, Map<Integer, PolicyValues> dimensions) {
        /**
         * Tests whether anything was imported.
         *
         * @return {@code true} if nothing was
         */
        public boolean isEmpty() {
            return this.global.isEmpty() && this.dimensions.values().stream().allMatch(PolicyValues::isEmpty);
        }
    }

    /**
     * Reads the old categories of a configuration file.
     *
     * @param file {@code config/ccapi.cfg}
     * @param errors receives a message for every value that cannot be imported
     * @return the values
     */
    public static Imported read(File file, Consumer<String> errors) {
        PolicyValues global = new PolicyValues();
        Map<Integer, PolicyValues> dimensions = new HashMap<>();

        if (!file.isFile()) {
            return new Imported(global, dimensions);
        }

        Configuration config = new Configuration(file);
        readHeights(config, global, dimensions, errors);

        ConfigCategory underground = category(config, UNDERGROUND);

        if (underground != null) {
            integer(underground, "Lava Level").filter(level -> level != UndergroundSettings.DEFAULT_LAVA_LEVEL)
                .ifPresent(level -> global.set(PolicyKeys.LAVA_LEVEL, OptionalInt.of(level)));
            integer(underground, "Sea Level").filter(level -> level != UndergroundSettings.DEFAULT_SEA_LEVEL)
                .ifPresent(level -> global.set(PolicyKeys.SEA_LEVEL, level));
            string(underground, "Cave Fluid").filter(fluid -> !fluid.isBlank())
                .ifPresent(fluid -> global.set(PolicyKeys.CAVE_FLUID, Optional.of(BlockSpec.parse(fluid))));

            for (String key : list(underground, "Disabled Features")) {
                feature(key, errors).ifPresent(feature -> global.set(PolicyKeys.feature(feature), false));
            }

            for (String line : list(underground, "Dimension Settings")) {
                dimensionLine(line, dimensions, errors);
            }
        }

        ConfigCategory placement = category(config, PLACEMENT);

        if (placement != null) {
            for (String id : list(placement, "Disabled Features")) {
                if (!id.isBlank()) {
                    global.set(PolicyKeys.placement(new ResourceLocation(id.trim())), false);
                }
            }
        }

        return new Imported(global, dimensions);
    }

    /**
     * Reads the old {@code Height Extension} category: extended dimensions, dimension overrides, depth fill and the
     * void damage level.
     */
    private static void readHeights(
        Configuration config,
        PolicyValues global,
        Map<Integer, PolicyValues> dimensions,
        Consumer<String> errors
    ) {
        ConfigCategory height = category(config, HEIGHT);

        if (height == null) {
            return;
        }

        int globalMinY = integer(height, "Global Minimum Y").orElse(PolicyKeys.MIN_Y.defaultValue());
        int globalMaxY = integer(height, "Global Maximum Y").orElse(PolicyKeys.MAX_Y.defaultValue());
        int voidDamageLevel = integer(height, "Void Damage Level").orElse(PolicyKeys.VOID_DAMAGE_LEVEL.defaultValue());

        if (voidDamageLevel != PolicyKeys.VOID_DAMAGE_LEVEL.defaultValue()) {
            global.set(PolicyKeys.VOID_DAMAGE_LEVEL, voidDamageLevel);
        }

        if (string(height, "Extend Custom World Types").filter(value -> value.trim().equalsIgnoreCase("false"))
            .isPresent()) {
            global.set(PolicyKeys.DEPTH_FILL, DepthFill.Mode.NONE);
        }

        for (String entry : list(height, "Extended Dimensions")) {
            try {
                PolicyValues values = dimensions.computeIfAbsent(
                    Integer.parseInt(entry.trim()),
                    ignored -> new PolicyValues()
                );
                values.set(PolicyKeys.HEIGHT_EXTENDED, true);

                if (globalMinY != PolicyKeys.MIN_Y.defaultValue()) {
                    values.set(PolicyKeys.MIN_Y, globalMinY);
                }

                if (globalMaxY != PolicyKeys.MAX_Y.defaultValue()) {
                    values.set(PolicyKeys.MAX_Y, globalMaxY);
                }
            } catch (NumberFormatException e) {
                errors.accept("extended dimension '" + entry + "' is not a number");
            }
        }

        HeightConfigParser.Result overrides = HeightConfigParser.parse(
            list(height, "Dimension Overrides").toArray(String[]::new),
            voidDamageLevel
        );
        overrides.errors().forEach(error -> errors.accept("dimension override " + error));
        overrides.requests().forEach((dimensionId, request) -> {
            PolicyValues values = dimensions.computeIfAbsent(dimensionId, ignored -> new PolicyValues());
            values.set(PolicyKeys.HEIGHT_EXTENDED, true);
            values.set(PolicyKeys.MIN_Y, request.minY());
            values.set(PolicyKeys.MAX_Y, request.topY());
            request.logicalHeight()
                .ifPresent(logical -> values.set(PolicyKeys.LOGICAL_HEIGHT, OptionalInt.of(logical)));

            if (request.voidDamageLevel() != voidDamageLevel) {
                values.set(PolicyKeys.VOID_DAMAGE_LEVEL, request.voidDamageLevel());
            }
        });
        overrides.lavaLevels()
            .forEach(
                (dimensionId, lavaLevel) -> dimensions.computeIfAbsent(dimensionId, ignored -> new PolicyValues())
                    .set(PolicyKeys.LAVA_LEVEL, OptionalInt.of(lavaLevel))
            );

        DepthFillConfigParser.Result fills = DepthFillConfigParser.parse(
            list(height, "Depth Fill").toArray(String[]::new)
        );
        fills.errors().forEach(error -> errors.accept("depth fill " + error));
        fills.fills().forEach((dimensionId, fill) -> {
            PolicyValues values = dimensions.computeIfAbsent(dimensionId, ignored -> new PolicyValues());
            values.set(PolicyKeys.DEPTH_FILL, fill.mode());

            if (fill.filler() != null) {
                values.set(PolicyKeys.DEPTH_FILL_BLOCK, Optional.of(fill.filler()));
            }
        });
    }

    /** Reads {@code <dimensionId>: fluid=...; lavaLevel=...; seaLevel=...; disable=a,b; enable=c}. */
    private static void dimensionLine(String line, Map<Integer, PolicyValues> dimensions, Consumer<String> errors) {
        if (line.isBlank()) {
            return;
        }

        int colon = line.indexOf(':');
        int dimensionId;

        try {
            dimensionId = Integer.parseInt(colon < 0 ? "" : line.substring(0, colon).trim());
        } catch (NumberFormatException e) {
            errors.accept("dimension setting '" + line + "': expected '<dimensionId>: key=value; ...'");

            return;
        }

        PolicyValues values = dimensions.computeIfAbsent(dimensionId, ignored -> new PolicyValues());

        for (String pair : line.substring(colon + 1).split(";")) {
            int equals = pair.indexOf('=');

            if (pair.isBlank() || equals < 0) {
                continue;
            }

            String key = pair.substring(0, equals).trim();
            String value = pair.substring(equals + 1).trim();

            try {
                switch (key) {
                    case "fluid" -> values.set(PolicyKeys.CAVE_FLUID, Optional.of(BlockSpec.parse(value)));
                    case "lavaLevel" -> values.set(PolicyKeys.LAVA_LEVEL, OptionalInt.of(Integer.parseInt(value)));
                    case "seaLevel" -> values.set(PolicyKeys.SEA_LEVEL, Integer.parseInt(value));
                    case "disable", "enable" -> {
                        for (String name : value.split(",")) {
                            feature(name, errors).ifPresent(
                                feature -> values.set(PolicyKeys.feature(feature), key.equals("enable"))
                            );
                        }
                    }
                    default -> errors.accept("dimension setting '" + line + "': unknown key '" + key + "'");
                }
            } catch (NumberFormatException e) {
                errors.accept("dimension setting '" + line + "': '" + key + "' is not a number");
            }
        }
    }

    private static Optional<VanillaFeature> feature(String key, Consumer<String> errors) {
        if (key.isBlank()) {
            return Optional.empty();
        }

        Optional<VanillaFeature> feature = VanillaFeature.byKey(key.trim());

        if (feature.isEmpty()) {
            errors.accept("unknown feature '" + key.trim() + "'");
        }

        return feature;
    }

    private static @Nullable ConfigCategory category(Configuration config, String name) {
        return config.hasCategory(name) ? config.getCategory(name) : null;
    }

    private static Optional<Integer> integer(ConfigCategory category, String name) {
        Property property = category.get(name);

        if (property == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(Integer.parseInt(property.getString().trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static Optional<String> string(ConfigCategory category, String name) {
        Property property = category.get(name);

        return property == null || property.isList() ? Optional.empty() : Optional.of(property.getString());
    }

    private static List<String> list(ConfigCategory category, String name) {
        Property property = category.get(name);

        return property == null || !property.isList() ? List.of() : List.of(property.getStringList());
    }
}
