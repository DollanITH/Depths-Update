package sayys.ccapi.platform.mixin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;

/**
 * What each {@link EngineFeature} needs: the one place that says "this needs that". A feature needs Mixins, each
 * named by its toggle and the module it belongs to. A Mixin counts only while its module is enabled, as Mixins apply
 * only then, unless the need reads its toggle alone ({@link Scope#TOGGLE_ONLY}). Modules need no other module: each works on its own, a feature of one that needs another's Mixins is
 * unavailable without them.
 *
 * <p>The requirements decide what a feature may do, not which Mixins apply: a toggle still switches only its own
 * Mixin. The resolution is a function of plain values ({@link #missing(EngineFeature, Set, Predicate)}), so it is
 * tested without a game; the game's answer is resolved once from the configuration
 * ({@link #isAvailable}, {@link #missing(EngineFeature)}).</p>
 */
public final class EngineRequirements {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    /** How a need counts its Mixin's module. */
    public enum Scope {
        /** The Mixin is needed, and a disabled module makes the feature unavailable too. */
        ALWAYS,
        /** The Mixin is needed only while its module is enabled. */
        WHILE_ENABLED,
        /**
         * Only the toggle counts, whether or not the module is enabled: for a feature reached from the other side of a
         * connection, whose modules may differ.
         */
        TOGGLE_ONLY
    }

    /**
     * A Mixin a feature needs.
     *
     * @param module the module the Mixin belongs to
     * @param toggle the Mixin's toggle key
     * @param scope how the module counts
     */
    public record Need(EngineModule module, String toggle, Scope scope) {
        /**
         * Tests whether this need is unmet.
         *
         * @param modules the enabled modules
         * @param toggles whether a toggle key is switched on
         * @return {@code true} if the feature lacks the Mixin
         */
        boolean unmet(Set<EngineModule> modules, Predicate<String> toggles) {
            if (this.scope != Scope.TOGGLE_ONLY && !modules.contains(this.module)) {
                return this.scope == Scope.ALWAYS;
            }

            return !toggles.test(this.toggle);
        }

        /** Whether this need, unmet, is so because its module is disabled rather than its Mixin switched off. */
        boolean byModule(Set<EngineModule> modules) {
            return this.scope != Scope.TOGGLE_ONLY && !modules.contains(this.module);
        }
    }

    /** The Mixins each feature needs, in the order they are reported. */
    private static final Map<EngineFeature, List<Need>> FEATURES = Map.of(
        EngineFeature.EXTENDED_HEIGHTS,
        needs(
            always(
                EngineModule.HEIGHT,
                "world",
                "worldServer",
                "netHandlerPlayServerHeightSync",
                "chunk",
                "chunkLight",
                "chunkPrimer",
                "anvilChunkLoader",
                "sPacketChunkData",
                "playerChunkMapEntry",
                "chunkCache",
                "worldProvider"
            ),
            // A deep world's generation relies on its marks and on dropping vanilla's floor at y = 0, which
            // chunkProviderServer starts and ends around every generator's call.
            whileEnabled(EngineModule.GENERATION, "chunkPrimerGeneration", "chunkMarks", "chunkProviderServer")
        ),
        EngineFeature.REGION_FEATURES,
        needs(always(EngineModule.PLACEMENT, "chunkProviderServerRegion")),
        EngineFeature.BEDROCK_FILTER,
        needs(always(EngineModule.GENERATION, "chunkPrimerGeneration", "chunkProviderServer")),
        // chunkProviderServer carries a buffer's marks over to the chunk built from it.
        EngineFeature.GENERATION_MARKS,
        needs(always(EngineModule.GENERATION, "chunkPrimerGeneration", "chunkMarks", "chunkProviderServer")),
        // A client may receive the settings of a dimension from a server whatever its own modules.
        EngineFeature.SERVER_PACKET_MAPPING,
        needs(toggleOnly(EngineModule.HEIGHT, "sPacketChunkData", "playerChunkMapEntry")),
        EngineFeature.CLIENT_PACKET_MAPPING,
        needs(toggleOnly(EngineModule.HEIGHT, "chunkClient")),
        // The render chunk grid, the walk between render chunks and the search for visible ones, then entities.
        EngineFeature.CLIENT_EXTENDED_RENDERING,
        needs(
            toggleOnly(
                EngineModule.HEIGHT,
                "viewFrustum",
                "renderGlobalChunkOffset",
                "renderGlobalTerrainBounds",
                "renderGlobal",
                "renderGlobalBounds"
            )
        )
    );

    private static volatile @Nullable Map<EngineFeature, List<String>> resolved;

    private EngineRequirements() {}

    private static List<Need> always(EngineModule module, String... toggles) {
        return Arrays.stream(toggles).map(toggle -> new Need(module, toggle, Scope.ALWAYS)).toList();
    }

    private static List<Need> whileEnabled(EngineModule module, String... toggles) {
        return Arrays.stream(toggles).map(toggle -> new Need(module, toggle, Scope.WHILE_ENABLED)).toList();
    }

    private static List<Need> toggleOnly(EngineModule module, String... toggles) {
        return Arrays.stream(toggles).map(toggle -> new Need(module, toggle, Scope.TOGGLE_ONLY)).toList();
    }

    @SafeVarargs
    private static List<Need> needs(List<Need>... groups) {
        List<Need> needs = new ArrayList<>();

        for (List<Need> group : groups) {
            needs.addAll(group);
        }

        return List.copyOf(needs);
    }

    /**
     * Returns the Mixins a feature needs.
     *
     * @param feature the feature
     * @return its needs, in the order they are reported
     */
    public static List<Need> needs(EngineFeature feature) {
        return FEATURES.getOrDefault(feature, List.of());
    }

    /**
     * Returns the toggles of the Mixins a feature needs that do not apply: switched off, or of a disabled module
     * unless the feature needs them only while that module is enabled or reads their toggles alone.
     *
     * @param feature the feature
     * @param modules the enabled modules
     * @param toggles whether a toggle key is switched on
     * @return the toggle keys, in the order of {@link #needs}; empty if the feature is available
     */
    public static List<String> missing(EngineFeature feature, Set<EngineModule> modules, Predicate<String> toggles) {
        return needs(feature).stream().filter(need -> need.unmet(modules, toggles)).map(Need::toggle).toList();
    }

    /**
     * Tests whether a feature is available in this game.
     *
     * @param feature the feature
     * @return {@code true} if every Mixin it needs applies
     */
    public static boolean isAvailable(EngineFeature feature) {
        return missing(feature).isEmpty();
    }

    /**
     * Returns the toggles of the Mixins a feature needs that do not apply in this game.
     *
     * @param feature the feature
     * @return the toggle keys; empty if the feature is available
     */
    public static List<String> missing(EngineFeature feature) {
        Map<EngineFeature, List<String>> current = resolved;

        if (current == null) {
            current = resolve();
            resolved = current;
        }

        return current.getOrDefault(feature, List.of());
    }

    private static synchronized Map<EngineFeature, List<String>> resolve() {
        Map<EngineFeature, List<String>> current = resolved;

        if (current != null) {
            return current;
        }

        Set<EngineModule> modules = EnumSet.noneOf(EngineModule.class);

        for (EngineModule module : EngineModule.values()) {
            if (module.isEnabled()) {
                modules.add(module);
            }
        }

        Map<EngineFeature, List<String>> missing = new EnumMap<>(EngineFeature.class);

        for (EngineFeature feature : EngineFeature.values()) {
            missing.put(feature, missing(feature, modules, EngineMixins.TOGGLES::isKeyEnabled));
            report(feature, modules, EngineMixins.TOGGLES::isKeyEnabled);
        }

        return Map.copyOf(missing);
    }

    /** Logs why a feature is unavailable, if it is: its modules disabled (expected), or Mixins switched off. */
    private static void report(EngineFeature feature, Set<EngineModule> modules, Predicate<String> toggles) {
        List<Need> unmet = needs(feature).stream().filter(need -> need.unmet(modules, toggles)).toList();
        List<String> disabled = unmet.stream()
            .filter(need -> need.byModule(modules))
            .map(Need::module)
            .distinct()
            .map(module -> "'" + name(module) + "'")
            .toList();
        List<String> off = unmet.stream().filter(need -> !need.byModule(modules)).map(Need::toggle).toList();

        if (!off.isEmpty()) {
            LOGGER.warn("{} unavailable: the Mixins {} are switched off", name(feature), off);
        } else if (!disabled.isEmpty()) {
            LOGGER.info("{} unavailable: module {} disabled", name(feature), String.join(", ", disabled));
        }
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
