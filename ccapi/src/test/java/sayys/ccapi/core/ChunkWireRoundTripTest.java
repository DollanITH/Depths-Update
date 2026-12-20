package sayys.ccapi.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Models how chunk sections travel between a server and a client with different section orders: the
 * packet loop of {@code SPacketChunkData#extractChunkData} and the client loop of {@code Chunk#read},
 * both iterating wire bits and reading or writing storage through the context. Sections are modelled
 * by their section Y.
 */
class ChunkWireRoundTripTest {
    private static final int[][] RANGES = {{0, 256}, {0, 512}, {-16, 256}, {-64, 320}, {-128, 384}, {-256, 256}};

    private record Packet(int mask, List<Integer> sections) {}

    private static Integer[] chunk(HeightContext height) {
        Integer[] storage = new Integer[height.totalStorageSections()];

        for (int sectionY = height.minSection(); sectionY <= height.maxSection(); sectionY++) {
            storage[height.toStorageIndex(sectionY << 4)] = sectionY;
        }

        return storage;
    }

    private static Packet write(HeightContext height, Integer[] storage, int filter) {
        int mask = 0;
        List<Integer> sections = new ArrayList<>();

        for (int bit = 0; bit < storage.length; bit++) {
            Integer section = storage[height.storageIndexOfWireBit(bit)];

            if (section != null && (filter & 1 << bit) != 0) {
                mask |= 1 << bit;
                sections.add(section);
            }
        }

        return new Packet(mask, sections);
    }

    private static Integer[] read(HeightContext height, Packet packet) {
        Integer[] storage = new Integer[height.totalStorageSections()];
        int next = 0;

        for (int bit = 0; bit < storage.length; bit++) {
            if ((packet.mask() & 1 << bit) != 0) {
                int section = packet.sections().get(next++);

                assertEquals(height.sectionYOfWireBit(bit), section, "section Y derived from bit " + bit);
                storage[height.storageIndexOfWireBit(bit)] = section;
            }
        }

        assertEquals(packet.sections().size(), next);

        return storage;
    }

    private static void assertRoundTrip(HeightContext server, HeightContext client, int filter) {
        Integer[] sent = chunk(server);
        Packet packet = write(server, sent, filter);
        Integer[] received = read(client, packet);

        for (int sectionY = client.minSection(); sectionY <= client.maxSection(); sectionY++) {
            Integer section = received[client.toStorageIndex(sectionY << 4)];

            if ((filter & 1 << server.wireBit(sectionY)) != 0) {
                assertEquals(sectionY, section, "section " + sectionY + " from " + server + " to " + client);
            } else {
                assertNull(section, "unsent section " + sectionY);
            }
        }

        assertEquals(packet.mask(), write(client, received, filter).mask());
    }

    @Test
    void fullChunksRoundTripBetweenAnyOrders() {
        for (int[] range : RANGES) {
            for (SectionOrder serverOrder : SectionOrder.values()) {
                for (SectionOrder clientOrder : SectionOrder.values()) {
                    HeightContext server = SectionOrderTest.context(range[0], range[1], serverOrder);
                    HeightContext client = SectionOrderTest.context(range[0], range[1], clientOrder);

                    assertRoundTrip(server, client, server.fullChunkSectionMask());
                }
            }
        }
    }

    @Test
    void partialUpdatesRoundTripBetweenAnyOrders() {
        HeightContext legacy = SectionOrderTest.context(-64, 320, SectionOrder.LEGACY);
        HeightContext modern = SectionOrderTest.context(-64, 320, SectionOrder.MODERN);
        int[] filters = {
            1 << legacy.wireBit(-1),
            1 << legacy.wireBit(-1) | 1 << legacy.wireBit(0),
            1 << legacy.wireBit(15) | 1 << legacy.wireBit(16),
            1 << legacy.wireBit(-4) | 1 << legacy.wireBit(19)};

        for (int filter : filters) {
            assertRoundTrip(legacy, modern, filter);
            assertRoundTrip(modern, legacy, filter);
            assertRoundTrip(modern, modern, filter);
        }
    }

    @Test
    void legacyPacketsMatchThePreviousProtocol() {
        HeightContext height = SectionOrderTest.context(-64, 320, SectionOrder.LEGACY);
        Integer[] storage = chunk(height);
        Packet packet = write(height, storage, height.fullChunkSectionMask());

        assertArrayEquals(storage, packet.sections().toArray(Integer[]::new));
    }
}
