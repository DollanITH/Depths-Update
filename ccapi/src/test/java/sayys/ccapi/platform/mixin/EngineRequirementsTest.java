package sayys.ccapi.platform.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

/** Tests {@link EngineRequirements}: what each feature needs, row by row. */
class EngineRequirementsTest {
    /** The toggles of the {@code height} module extended heights always need, in their order. */
    private static final List<String> HEIGHT_MIXINS = List.of(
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
    );

    @Test
    void extendedHeightsNeedTheMarksOnlyWhileGenerationIsEnabled() {
        Set<EngineModule> all = EnumSet.allOf(EngineModule.class);
        Set<EngineModule> withoutGeneration = EnumSet.complementOf(EnumSet.of(EngineModule.GENERATION));

        assertEquals(
            List.of("chunkMarks"),
            EngineRequirements.missing(EngineFeature.EXTENDED_HEIGHTS, all, key -> !key.equals("chunkMarks"))
        );
        assertEquals(
            List.of(),
            EngineRequirements.missing(
                EngineFeature.EXTENDED_HEIGHTS,
                withoutGeneration,
                key -> !key.equals("chunkMarks")
            )
        );
    }

    @Test
    void theFilterAndTheMarksNeedGenerationsMixins() {
        Set<EngineModule> all = EnumSet.allOf(EngineModule.class);
        Set<EngineModule> withoutGeneration = EnumSet.complementOf(EnumSet.of(EngineModule.GENERATION));

        assertEquals(List.of(), EngineRequirements.missing(EngineFeature.BEDROCK_FILTER, all, key -> true));
        assertEquals(
            List.of("chunkPrimerGeneration", "chunkProviderServer"),
            EngineRequirements.missing(EngineFeature.BEDROCK_FILTER, withoutGeneration, key -> true)
        );
        assertEquals(
            List.of("chunkMarks"),
            EngineRequirements.missing(EngineFeature.GENERATION_MARKS, all, key -> !key.equals("chunkMarks"))
        );
        assertEquals(
            List.of(),
            EngineRequirements.missing(EngineFeature.BEDROCK_FILTER, all, key -> !key.equals("chunkMarks"))
        );
    }

    @Test
    void regionFeaturesNeedTheirMarkingMixin() {
        Set<EngineModule> all = EnumSet.allOf(EngineModule.class);
        Set<EngineModule> withoutPlacement = EnumSet.complementOf(EnumSet.of(EngineModule.PLACEMENT));

        assertEquals(List.of(), EngineRequirements.missing(EngineFeature.REGION_FEATURES, all, key -> true));
        assertEquals(
            List.of("chunkProviderServerRegion"),
            EngineRequirements.missing(
                EngineFeature.REGION_FEATURES,
                all,
                key -> !key.equals("chunkProviderServerRegion")
            )
        );
        assertEquals(
            List.of("chunkProviderServerRegion"),
            EngineRequirements.missing(EngineFeature.REGION_FEATURES, withoutPlacement, key -> true)
        );
    }

    @Test
    void aNeedOfADisabledModuleIsMissing() {
        Set<EngineModule> withoutHeight = EnumSet.complementOf(
            EnumSet.of(EngineModule.HEIGHT, EngineModule.GENERATION)
        );

        assertEquals(
            HEIGHT_MIXINS,
            EngineRequirements.missing(EngineFeature.EXTENDED_HEIGHTS, withoutHeight, key -> true)
        );
        assertEquals(
            List.of("chunkLight"),
            EngineRequirements.missing(
                EngineFeature.EXTENDED_HEIGHTS,
                EnumSet.allOf(EngineModule.class),
                key -> !key.equals("chunkLight")
            )
        );
    }

    @Test
    void thePacketMappingReadsItsTogglesWhateverTheModules() {
        Set<EngineModule> none = EnumSet.noneOf(EngineModule.class);
        Set<EngineModule> all = EnumSet.allOf(EngineModule.class);

        for (Set<EngineModule> modules : List.of(none, all)) {
            assertEquals(
                List.of(),
                EngineRequirements.missing(EngineFeature.SERVER_PACKET_MAPPING, modules, key -> true)
            );
            assertEquals(
                List.of(),
                EngineRequirements.missing(EngineFeature.CLIENT_PACKET_MAPPING, modules, key -> true)
            );
            assertEquals(
                List.of("playerChunkMapEntry"),
                EngineRequirements.missing(
                    EngineFeature.SERVER_PACKET_MAPPING,
                    modules,
                    key -> !key.equals("playerChunkMapEntry")
                )
            );
            assertEquals(
                List.of("chunkClient"),
                EngineRequirements.missing(
                    EngineFeature.CLIENT_PACKET_MAPPING,
                    modules,
                    key -> !key.equals("chunkClient")
                )
            );
        }
    }

    @Test
    void theCallThatGeneratesAChunkIsNeededByTheFilterTheMarksAndDeepWorlds() {
        Set<EngineModule> all = EnumSet.allOf(EngineModule.class);
        Set<EngineModule> withoutGeneration = EnumSet.complementOf(EnumSet.of(EngineModule.GENERATION));
        Predicate<String> off = key -> !key.equals("chunkProviderServer");

        assertEquals(
            List.of("chunkProviderServer"),
            EngineRequirements.missing(EngineFeature.BEDROCK_FILTER, all, off)
        );
        assertEquals(
            List.of("chunkProviderServer"),
            EngineRequirements.missing(EngineFeature.GENERATION_MARKS, all, off)
        );
        assertEquals(
            List.of("chunkProviderServer"),
            EngineRequirements.missing(EngineFeature.EXTENDED_HEIGHTS, all, off)
        );
        assertEquals(List.of(), EngineRequirements.missing(EngineFeature.EXTENDED_HEIGHTS, withoutGeneration, off));
    }

    @Test
    void clientRenderingReadsItsTogglesWhateverTheModules() {
        for (Set<EngineModule> modules : List.of(
            EnumSet.noneOf(EngineModule.class),
            EnumSet.allOf(EngineModule.class)
        )) {
            assertEquals(
                List.of(),
                EngineRequirements.missing(EngineFeature.CLIENT_EXTENDED_RENDERING, modules, key -> true)
            );
            assertEquals(
                List.of("viewFrustum", "renderGlobalBounds"),
                EngineRequirements.missing(
                    EngineFeature.CLIENT_EXTENDED_RENDERING,
                    modules,
                    key -> !key.equals("viewFrustum") && !key.equals("renderGlobalBounds")
                )
            );
        }
    }
}
