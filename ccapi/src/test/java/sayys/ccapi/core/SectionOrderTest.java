package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.height.HeightLayout;

class SectionOrderTest {
    private static final int[][] RANGES = {
        {0, 256},
        {0, 512},
        {-16, 256},
        {-64, 320},
        {-64, 256},
        {-128, 384},
        {-256, 256}};

    static HeightContext context(int minY, int maxY, SectionOrder order) {
        return new HeightContext(Layouts.fromTop(minY, maxY), order, -128);
    }

    static Stream<Arguments> contexts() {
        Stream.Builder<Arguments> builder = Stream.builder();

        for (SectionOrder order : SectionOrder.values()) {
            for (int[] range : RANGES) {
                builder.add(Arguments.of(context(range[0], range[1], order)));
            }
        }

        return builder.build();
    }

    @ParameterizedTest
    @MethodSource("contexts")
    void storageIndicesAreBijective(HeightContext height) {
        Set<Integer> indices = new HashSet<>();

        for (int sectionY = height.minSection(); sectionY <= height.maxSection(); sectionY++) {
            int index = height.toStorageIndex(sectionY << 4);

            assertTrue(
                index >= 0 && index < height.totalStorageSections(),
                "index of section " + sectionY + " in " + height
            );
            assertTrue(indices.add(index), "index " + index + " used twice in " + height);
            assertEquals(sectionY, height.fromStorageIndex(index));
        }

        assertEquals(height.totalStorageSections(), indices.size());
    }

    @ParameterizedTest
    @MethodSource("contexts")
    void outsideSectionsAndIndicesAreRejected(HeightContext height) {
        assertEquals(-1, height.toStorageIndex(height.minY() - 1));
        assertEquals(-1, height.toStorageIndex(height.topY()));
        assertEquals(Integer.MIN_VALUE, height.fromStorageIndex(-1));
        assertEquals(Integer.MIN_VALUE, height.fromStorageIndex(height.totalStorageSections()));
        assertEquals(-1, height.wireBit(height.minSection() - 1));
        assertEquals(-1, height.wireBit(height.maxSection() + 1));
        assertEquals(-1, height.storageIndexOfWireBit(-1));
        assertEquals(-1, height.storageIndexOfWireBit(height.totalStorageSections()));
    }

    @ParameterizedTest
    @MethodSource("contexts")
    void wireBitsKeepTheLegacyOrder(HeightContext height) {
        HeightContext legacy = height.withSectionOrder(SectionOrder.LEGACY);
        Set<Integer> storage = new HashSet<>();

        for (int sectionY = height.minSection(); sectionY <= height.maxSection(); sectionY++) {
            int bit = height.wireBit(sectionY);

            assertEquals(legacy.toStorageIndex(sectionY << 4), bit, "bit of section " + sectionY);
            assertEquals(height.toStorageIndex(sectionY << 4), height.storageIndexOfWireBit(bit));
            assertEquals(sectionY, height.sectionYOfWireBit(bit));
            assertTrue(storage.add(height.storageIndexOfWireBit(bit)));
        }
    }

    @ParameterizedTest
    @MethodSource("contexts")
    void wireIsIdentityExactlyForLegacyOrRangesStartingAtZero(HeightContext height) {
        boolean expected = height.sectionOrder() == SectionOrder.LEGACY || height.minY() == 0;

        assertEquals(expected, height.isWireIdentity());
    }

    @ParameterizedTest
    @MethodSource("contexts")
    void fullChunkMaskDoesNotDependOnTheOrder(HeightContext height) {
        assertEquals(
            height.withSectionOrder(SectionOrder.LEGACY).fullChunkSectionMask(),
            height.fullChunkSectionMask()
        );
    }

    @Test
    void legacyKeepsVanillaIndicesAndAppendsNegativeSections() {
        HeightContext height = context(-64, 320, SectionOrder.LEGACY);

        for (int sectionY = 0; sectionY <= 19; sectionY++) {
            assertEquals(sectionY, height.toStorageIndex(sectionY << 4));
        }

        assertEquals(20, height.toStorageIndex(-16));
        assertEquals(23, height.toStorageIndex(-64));
        assertEquals(16, context(-16, 256, SectionOrder.LEGACY).toStorageIndex(-1));
    }

    @Test
    void modernStartsAtTheLowestSection() {
        HeightContext height = context(-64, 320, SectionOrder.MODERN);

        assertEquals(0, height.toStorageIndex(-64));
        assertEquals(3, height.toStorageIndex(-1));
        assertEquals(4, height.toStorageIndex(0));
        assertEquals(23, height.toStorageIndex(319));
        assertEquals(0, context(-16, 256, SectionOrder.MODERN).toStorageIndex(-1));
    }

    @Test
    void ordersAgreeWhenTheRangeStartsAtZero() {
        for (int[] range : new int[][]{{0, 256}, {0, 512}}) {
            HeightContext legacy = context(range[0], range[1], SectionOrder.LEGACY);
            HeightContext modern = context(range[0], range[1], SectionOrder.MODERN);

            for (int y = range[0]; y < range[1]; y += 16) {
                assertEquals(legacy.toStorageIndex(y), modern.toStorageIndex(y));
            }
        }
    }

    @Test
    void thirtyTwoSectionsUseEveryMaskBit() {
        assertEquals(-1, context(-256, 256, SectionOrder.MODERN).fullChunkSectionMask());
        assertEquals(-1, context(-128, 384, SectionOrder.LEGACY).fullChunkSectionMask());
    }

    @Test
    void copiesKeepTheOrder() {
        HeightContext height = context(-64, 320, SectionOrder.MODERN);

        assertEquals(SectionOrder.MODERN, height.withVoidDamageLevel(-100).sectionOrder());
        assertEquals(SectionOrder.LEGACY, new HeightContext(-64, 320, -128).sectionOrder());
    }

    @Test
    void resolvesConfiguredOrdersWithFallbacks() {
        List<String> warnings = new ArrayList<>();

        assertEquals(SectionOrder.MODERN, SectionOrder.resolve(SectionOrder.MODERN, true, warnings::add));
        assertEquals(SectionOrder.LEGACY, SectionOrder.resolve(SectionOrder.LEGACY, true, warnings::add));
        assertEquals(SectionOrder.LEGACY, SectionOrder.resolve(SectionOrder.LEGACY, false, warnings::add));
        assertTrue(warnings.isEmpty());

        assertEquals(SectionOrder.LEGACY, SectionOrder.resolve(SectionOrder.MODERN, false, warnings::add));
        assertEquals(1, warnings.size());
    }

    @Test
    void apiHelpersFollowTheOrder() {
        HeightInfo info = context(-64, 320, SectionOrder.MODERN);

        assertEquals(4, info.sectionIndex(0));
        assertEquals(-4, info.sectionYAt(0));
        assertEquals(-1, info.sectionIndex(320));
        assertEquals(20, context(-64, 320, SectionOrder.LEGACY).sectionIndex(-1));
    }
}
