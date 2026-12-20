package sayys.ccapi.platform.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.WritableArea;

class RegionFeaturesTest {
    @Test
    void theRegionAreaIsThreeByThreeChunksLessTheirOutermostColumns() {
        WritableArea area = WritableArea.ofRegion(2, -3);

        assertEquals(new WritableArea(17, -63, 62, -18), area);
        assertEquals(15, area.distanceToEdge(new BlockPos(32, 0, -48)), "a chunk's corner has 15 blocks of room");
        assertTrue(area.contains(new BlockPos(47, 64, -33)));
        assertFalse(area.contains(new BlockPos(16, 64, -40)));
    }

    @Test
    void aChunkIsReadyOnceTheEightAroundItAreLoaded() {
        Set<Long> loaded = new HashSet<>();

        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                loaded.add(ChunkPos.asLong(x, z));
            }
        }

        assertTrue(RegionFeatures.isSurrounded(provider(loaded), 0, 0));
        assertFalse(RegionFeatures.isSurrounded(provider(loaded), 1, 0));
        loaded.remove(ChunkPos.asLong(1, 1));
        assertFalse(RegionFeatures.isSurrounded(provider(loaded), 0, 0));
    }

    @Test
    void pendingChunksSurviveSavingAndRunOnce() {
        RegionPending pending = new RegionPending("test");
        pending.add(3, -7);
        pending.add(-100000, 250000);

        RegionPending loaded = new RegionPending("test");
        loaded.readFromNBT(pending.writeToNBT(new NBTTagCompound()));

        assertTrue(loaded.contains(3, -7));
        assertTrue(loaded.contains(-100000, 250000));
        assertTrue(loaded.remove(3, -7));
        assertFalse(loaded.remove(3, -7), "a chunk's region features run once");
    }

    private static IChunkProvider provider(Set<Long> loaded) {
        return new IChunkProvider() {
            @Override
            public @Nullable Chunk getLoadedChunk(int x, int z) {
                return loaded.contains(ChunkPos.asLong(x, z)) ? new Chunk(null, x, z) : null;
            }

            @Override
            public Chunk provideChunk(int x, int z) {
                throw new UnsupportedOperationException();
            }

            @Override
            public boolean tick() {
                return false;
            }

            @Override
            public String makeString() {
                return "test";
            }

            @Override
            public boolean isChunkGeneratedAt(int x, int z) {
                return loaded.contains(ChunkPos.asLong(x, z));
            }
        };
    }
}
