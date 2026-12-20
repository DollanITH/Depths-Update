package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import sayys.ccapi.api.height.HeightLayout;

class HeightContextTest {
    private static HeightContext context(int minY, int maxY) {
        return new HeightContext(minY, maxY, -128);
    }

    private static void assertBijective(HeightContext height) {
        Set<Integer> indices = new HashSet<>();

        for (int sectionY = height.minSection(); sectionY <= height.maxSection(); sectionY++) {
            int index = height.toStorageIndex(sectionY << 4);

            assertTrue(
                index >= 0 && index < height.totalStorageSections(),
                "index of section " + sectionY + " in " + height
            );
            assertTrue(indices.add(index), "index " + index + " used twice in " + height);
            assertEquals(
                sectionY,
                height.fromStorageIndex(index),
                "round trip of section " + sectionY + " in " + height
            );
        }

        assertEquals(height.totalStorageSections(), indices.size());
    }

    @Test
    void storageIndicesAreBijectiveForEveryShape() {
        assertBijective(HeightContext.VANILLA);
        assertBijective(context(-64, 320));
        assertBijective(context(-64, 256));
        assertBijective(context(0, 512));
        assertBijective(context(-256, 256));
        assertBijective(context(-128, 384));
    }

    @Test
    void sectionsAreClampedIntoTheRange() {
        HeightContext height = context(-64, 320);

        assertEquals(-4, height.clampSectionY(-100));
        assertEquals(-4, height.clampSectionY(-4));
        assertEquals(-1, height.clampSectionY(-1));
        assertEquals(19, height.clampSectionY(19));
        assertEquals(19, height.clampSectionY(25));
        assertEquals(0, HeightContext.VANILLA.clampSectionY(-3));
        assertEquals(15, HeightContext.VANILLA.clampSectionY(16));
    }

    @Test
    void vanillaSectionsKeepTheirVanillaIndices() {
        HeightContext height = context(-64, 320);

        for (int sectionY = 0; sectionY < 16; sectionY++) {
            assertEquals(sectionY, height.toStorageIndex(sectionY << 4));
        }

        assertEquals(16, height.toStorageIndex(256));
        assertEquals(19, height.toStorageIndex(319));
        assertEquals(20, height.toStorageIndex(-1));
        assertEquals(23, height.toStorageIndex(-64));
    }

    @Test
    void theDirectPathOfVanillaSectionsAgreesWithTheLookup() {
        assertTrue(HeightContext.VANILLA.vanillaSectionsInPlace());
        assertTrue(context(-64, 320).vanillaSectionsInPlace());
        assertTrue(SectionOrderTest.context(0, 512, SectionOrder.MODERN).vanillaSectionsInPlace());
        assertFalse(SectionOrderTest.context(-64, 320, SectionOrder.MODERN).vanillaSectionsInPlace());

        for (HeightContext height : new HeightContext[]{
            HeightContext.VANILLA,
            context(-64, 320),
            context(0, 512),
            SectionOrderTest.context(-64, 320, SectionOrder.MODERN)}) {
            for (int sectionY = height.minSection() - 2; sectionY <= height.maxSection() + 2; sectionY++) {
                int index = height.sectionToStorageIndex(sectionY);
                boolean inRange = sectionY >= height.minSection() && sectionY <= height.maxSection();

                assertEquals(
                    inRange ? sectionY : Integer.MIN_VALUE,
                    height.fromStorageIndex(index),
                    "section " + sectionY + " in " + height
                );
            }
        }

        assertEquals(4, SectionOrderTest.context(-64, 320, SectionOrder.MODERN).sectionToStorageIndex(0));
        assertEquals(-1, HeightContext.VANILLA.sectionToStorageIndex(16));
    }

    @Test
    void positionsOutsideTheRangeHaveNoIndex() {
        HeightContext height = context(-64, 320);

        assertEquals(-1, height.toStorageIndex(-65));
        assertEquals(-1, height.toStorageIndex(320));
        assertEquals(Integer.MIN_VALUE, height.fromStorageIndex(height.totalStorageSections()));
        assertEquals(Integer.MIN_VALUE, height.fromStorageIndex(-1));
    }

    @Test
    void boundsAndExtensionFollowTheRange() {
        HeightContext height = context(-64, 320);

        assertTrue(height.isInBounds(-64));
        assertTrue(height.isInBounds(319));
        assertFalse(height.isInBounds(320));
        assertFalse(height.isInBounds(-65));
        assertTrue(height.isExtended());
        assertFalse(HeightContext.VANILLA.isExtended());
        assertEquals(384, height.height());
    }

    @Test
    void sectionMaskCoversEverySection() {
        assertEquals(0xFFFF, HeightContext.VANILLA.fullChunkSectionMask());
        assertEquals((1 << 24) - 1, context(-64, 320).fullChunkSectionMask());
        assertEquals(-1, context(-256, 256).fullChunkSectionMask());
    }

    @Test
    void invalidRangesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> context(-60, 320));
        assertThrows(IllegalArgumentException.class, () -> context(-64, 330));
        assertThrows(IllegalArgumentException.class, () -> context(64, 64));
        assertThrows(IllegalArgumentException.class, () -> context(-256, 512));
    }

    @Test
    void rangesMustContainTheVanillaRange() {
        // Storage keeps sections 0..15 at their vanilla indices, so they have to exist.
        assertThrows(IllegalArgumentException.class, () -> context(64, 320));
        assertThrows(IllegalArgumentException.class, () -> context(-64, 240));
    }

    @Test
    void logicalHeightAndVoidLevelCarryOver() {
        HeightContext height = new HeightContext(new HeightLayout(-64, 320, 192), -100);

        assertEquals(192, height.logicalHeight());
        assertEquals(128, Layouts.logicalTopY(height.layout()));

        HeightContext relevelled = height.withVoidDamageLevel(-90);

        assertEquals(height.layout(), relevelled.layout());
        assertEquals(-90, relevelled.voidDamageLevel());
        assertEquals(384, context(-64, 320).logicalHeight());
    }

    @Test
    void heightInfoFollowsModernVanilla() {
        HeightContext height = new HeightContext(HeightLayout.MODERN_OVERWORLD, -128);

        assertEquals(-64, height.minY());
        assertEquals(319, height.maxY());
        assertEquals(384, height.height());
        assertEquals(320, height.topY());
        assertTrue(height.isInBounds(-64));
        assertTrue(height.isInBounds(319));
        assertFalse(height.isInBounds(-65));
        assertFalse(height.isInBounds(320));
    }
}
