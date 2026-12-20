package sayys.ccapi.core;

import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.api.height.SectionPos;

/**
 * Height range of a world, with the mappings between its index spaces.
 *
 * <ul>
 *   <li>Section Y: {@code y >> 4}, signed, {@code minSection..maxSection}.</li>
 *   <li>Storage index: position in {@code Chunk#storageArrays} and {@code Chunk#entityLists}, in the
 *       world's {@link SectionOrder}.</li>
 *   <li>Wire bit: bit and position of a section in chunk packets, always in {@link SectionOrder#LEGACY}
 *       order, so packets do not depend on either side's storage order.</li>
 * </ul>
 */
public final class HeightContext implements HeightInfo {
    public static final int MAX_STORAGE_SECTIONS = 32;
    private static final int VANILLA_TOP = HeightLayout.VANILLA.height();
    private static final int VANILLA_SECTIONS = VANILLA_TOP / SectionPos.SECTION_SIZE;

    /** Declared before {@link #VANILLA}, whose construction reads it. */
    private static final SectionOrder WIRE_ORDER = SectionOrder.LEGACY;

    public static final HeightContext VANILLA = new HeightContext(0, 256, -64);

    private final HeightLayout layout;
    private final SectionOrder sectionOrder;
    private final int minY;
    private final int maxY;
    private final int totalHeight;
    private final int minSection;
    private final int maxSection;
    private final int negativeSections;
    private final int upperSections;
    private final int totalStorageSections;
    private final int voidDamageLevel;

    /** Storage index by {@code sectionY - minSection}. */
    private final int[] storageBySection;
    /** Section Y by storage index. */
    private final int[] sectionByStorage;
    /** Wire bit by {@code sectionY - minSection}. */
    private final int[] wireBySection;
    /** Storage index by wire bit. */
    private final int[] storageByWire;
    private final boolean identityWire;
    /** Whether sections {@code 0..15} are stored at their own Y, so that their index needs no lookup. */
    private final boolean vanillaSectionsInPlace;

    public HeightContext(int minY, int maxY, int voidDamageLevel) {
        this(Layouts.fromTop(minY, maxY), voidDamageLevel);
    }

    public HeightContext(HeightLayout layout, int voidDamageLevel) {
        this(layout, SectionOrder.LEGACY, voidDamageLevel);
    }

    public HeightContext(HeightLayout layout, SectionOrder sectionOrder, int voidDamageLevel) {
        int minY = layout.minY();
        int maxY = Layouts.topY(layout);

        checkSections(minY, maxY);

        this.layout = layout;
        this.sectionOrder = sectionOrder;
        this.minY = minY;
        this.maxY = maxY;
        this.totalHeight = maxY - minY;
        this.minSection = SectionPos.blockToSectionCoord(minY);
        this.maxSection = (maxY - 1) >> 4;
        this.negativeSections = Math.max(0, -SectionPos.blockToSectionCoord(minY));
        this.upperSections = Math.max(0, SectionPos.blockToSectionCoord(maxY - 1) - (VANILLA_SECTIONS - 1));
        this.totalStorageSections = VANILLA_SECTIONS + upperSections + negativeSections;
        this.voidDamageLevel = voidDamageLevel;

        int sections = maxSection - minSection + 1;
        this.storageBySection = new int[sections];
        this.sectionByStorage = new int[sections];
        this.wireBySection = new int[sections];
        this.storageByWire = new int[sections];
        boolean identity = true;

        for (int sectionY = minSection; sectionY <= maxSection; sectionY++) {
            int storage = sectionOrder.indexOf(sectionY, minSection, maxSection);
            int wire = WIRE_ORDER.indexOf(sectionY, minSection, maxSection);

            this.storageBySection[sectionY - minSection] = storage;
            this.sectionByStorage[storage] = sectionY;
            this.wireBySection[sectionY - minSection] = wire;
            this.storageByWire[wire] = storage;
            identity &= storage == wire;
        }

        this.identityWire = identity;

        boolean vanillaInPlace = minSection <= 0 && maxSection >= VANILLA_SECTIONS - 1;

        for (int sectionY = 0; vanillaInPlace && sectionY < VANILLA_SECTIONS; sectionY++) {
            vanillaInPlace = storageBySection[sectionY - minSection] == sectionY;
        }

        this.vanillaSectionsInPlace = vanillaInPlace;
    }

    /**
     * Returns a copy with another void damage level.
     *
     * @param voidDamageLevel the void damage level
     * @return the context
     */
    public HeightContext withVoidDamageLevel(int voidDamageLevel) {
        return new HeightContext(this.layout, this.sectionOrder, voidDamageLevel);
    }

    /**
     * Returns a copy with another section order.
     *
     * @param order the section order
     * @return the context
     */
    public HeightContext withSectionOrder(SectionOrder order) {
        return order == this.sectionOrder ? this : new HeightContext(this.layout, order, this.voidDamageLevel);
    }

    /**
     * Validates that a range can be stored: section aligned, containing the vanilla range
     * {@code 0..255} that keeps its vanilla positions in chunk packets, and at most
     * {@value #MAX_STORAGE_SECTIONS} sections, the capacity of the chunk packet bitmask.
     *
     * @param minY the lowest block Y coordinate
     * @param maxY the exclusive top block Y coordinate
     * @throws IllegalArgumentException if the range cannot be stored
     */
    public static void checkSections(int minY, int maxY) {
        if (minY % SectionPos.SECTION_SIZE != 0) {
            throw new IllegalArgumentException("minY must be a multiple of 16, got " + minY);
        }

        if (maxY % SectionPos.SECTION_SIZE != 0) {
            throw new IllegalArgumentException("maxY must be a multiple of 16, got " + maxY);
        }

        if (minY > 0 || maxY < VANILLA_TOP) {
            throw new IllegalArgumentException(
                "Height " + minY + ".." + maxY + " must contain the vanilla range 0..256"
            );
        }

        int sections = (maxY - minY) >> 4;

        if (sections > MAX_STORAGE_SECTIONS) {
            throw new IllegalArgumentException(
                "Height "
                    + minY
                    + ".."
                    + maxY
                    + " needs "
                    + sections
                    + " chunk sections, which exceeds the "
                    + MAX_STORAGE_SECTIONS
                    + " a section bitmask can hold"
            );
        }
    }

    /**
     * Converts a block Y coordinate to the storage index of its section.
     *
     * @param y the block Y coordinate
     * @return the storage index, or {@code -1} outside the range
     */
    public int toStorageIndex(int y) {
        return sectionToStorageIndex(SectionPos.blockToSectionCoord(y));
    }

    /**
     * Converts a section Y to its storage index. Read for every block of a chunk, so the vanilla sections take a
     * direct path when they are stored in place.
     *
     * @param sectionY the section Y
     * @return the storage index, or {@code -1} outside the range
     */
    public int sectionToStorageIndex(int sectionY) {
        if (vanillaSectionsInPlace && sectionY >>> 4 == 0) {
            return sectionY;
        }

        return sectionY >= minSection && sectionY <= maxSection ? storageBySection[sectionY - minSection] : -1;
    }

    /**
     * Converts a storage index to the section Y it holds.
     *
     * @param index the storage index
     * @return the section Y, or {@link Integer#MIN_VALUE} for an invalid index
     */
    public int fromStorageIndex(int index) {
        return index >= 0 && index < sectionByStorage.length ? sectionByStorage[index] : Integer.MIN_VALUE;
    }

    /**
     * Converts a section Y to its bit in chunk packets.
     *
     * @param sectionY the section Y
     * @return the wire bit, or {@code -1} outside the range
     */
    public int wireBit(int sectionY) {
        return sectionY >= minSection && sectionY <= maxSection ? wireBySection[sectionY - minSection] : -1;
    }

    /**
     * Converts a bit of a chunk packet to the storage index of its section.
     *
     * @param bit the wire bit
     * @return the storage index, or {@code -1} for an invalid bit
     */
    public int storageIndexOfWireBit(int bit) {
        return bit >= 0 && bit < storageByWire.length ? storageByWire[bit] : -1;
    }

    /**
     * Converts a bit of a chunk packet to its section Y.
     *
     * @param bit the wire bit
     * @return the section Y, or {@link Integer#MIN_VALUE} for an invalid bit
     */
    public int sectionYOfWireBit(int bit) {
        return fromStorageIndex(storageIndexOfWireBit(bit));
    }

    /**
     * Whether sections {@code 0..15} are stored at their own Y as index, as vanilla's code indexes them.
     *
     * @return true if vanilla's sections are in place
     */
    public boolean vanillaSectionsInPlace() {
        return vanillaSectionsInPlace;
    }

    /**
     * Whether wire bits equal storage indices, so packets need no remapping.
     *
     * @return true if the mapping between wire bits and storage indices is the identity
     */
    public boolean isWireIdentity() {
        return identityWire;
    }

    /**
     * Clamps a section Y into this range, as vanilla clamps entity sections into {@code 0..15}.
     *
     * @param sectionY the section Y coordinate
     * @return the nearest section Y inside the range
     */
    public int clampSectionY(int sectionY) {
        return Math.clamp(sectionY, minSection, maxSection);
    }

    @Override
    public int sectionIndex(int y) {
        return toStorageIndex(y);
    }

    @Override
    public int sectionYAt(int index) {
        return fromStorageIndex(index);
    }

    @Override
    public boolean isInBounds(int y) {
        return y >= minY && y < maxY;
    }

    /** Whether this context extends beyond vanilla [0, 256). */
    @Override
    public boolean isExtended() {
        return minY < 0 || maxY > VANILLA_TOP;
    }

    @Override
    public int minY() {
        return minY;
    }
    public int topY() {
        return maxY;
    }
    @Override
    public int height() {
        return totalHeight;
    }
    public int minSection() {
        return minSection;
    }
    public int maxSection() {
        return maxSection;
    }
    public int negativeSections() {
        return negativeSections;
    }
    public int upperSections() {
        return upperSections;
    }
    public int totalStorageSections() {
        return totalStorageSections;
    }
    @Override
    public int voidDamageLevel() {
        return voidDamageLevel;
    }
    @Override
    public int logicalHeight() {
        return layout.logicalHeight();
    }
    public HeightLayout layout() {
        return layout;
    }
    public SectionOrder sectionOrder() {
        return sectionOrder;
    }

    /**
     * Returns the full-chunk bitmask for network packets: one bit per section.
     */
    public int fullChunkSectionMask() {
        if (totalStorageSections >= MAX_STORAGE_SECTIONS) {
            return -1; // all 32 bits set;
        }

        return (1 << totalStorageSections) - 1;
    }

    @Override
    public String toString() {
        return "HeightContext[minY="
            + minY
            + ", maxY="
            + (maxY - 1)
            + ", logicalHeight="
            + layout.logicalHeight()
            + ", sections="
            + totalStorageSections
            + " (vanilla=16, upper="
            + upperSections
            + ", negative="
            + negativeSections
            + "), order="
            + sectionOrder
            + "]";
    }
}
