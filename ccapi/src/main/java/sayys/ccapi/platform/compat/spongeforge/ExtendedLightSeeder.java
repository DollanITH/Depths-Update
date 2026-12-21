package sayys.ccapi.platform.compat.spongeforge;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.function.BiFunction;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/** Rebuilds block light from extended-height emitters after Sponge fills a chunk directly. */
public final class ExtendedLightSeeder {
    private static final int QUEUE_MAX_INTS = 1 << 20;
    private static final int[][] OFFSETS = {
        {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };

    private ExtendedLightSeeder() {}

    public static void seedExtendedLight(Chunk chunk) {
        World world = chunk.getWorld();

        if (world == null) {
            return;
        }

        HeightContext height = HeightManager.get(world);

        if (!height.isExtended()) {
            return;
        }

        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int index = 0; index < sections.length; index++) {
            int sectionY = height.fromStorageIndex(index);

            if (sectionY == Integer.MIN_VALUE || (sectionY >= 0 && sectionY < 16)) {
                continue;
            }

            ExtendedBlockStorage section = sections[index];

            if (section == null || section == Chunk.NULL_BLOCK_STORAGE) {
                continue;
            }

            int baseY = sectionY << 4;

            for (int localX = 0; localX < 16; localX++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localY = 0; localY < 16; localY++) {
                        int y = baseY + localY;

                        if (y < height.minY() || y >= height.topY()) {
                            continue;
                        }

                        int x = (chunk.x << 4) + localX;
                        int z = (chunk.z << 4) + localZ;
                        pos.setPos(x, y, z);
                        IBlockState state = section.get(localX, localY, localZ);
                        int emission = state.getLightValue(world, pos);

                        if (emission > 0) {
                            propagate(chunk, world, height, x, y, z, emission);
                            world.notifyLightSet(pos);
                        }
                    }
                }
            }
        }
    }

    private static void propagate(
        Chunk sourceChunk,
        World world,
        HeightContext height,
        int startX,
        int startY,
        int startZ,
        int emission
    ) {
        int[] queue = new int[4096 * 4];
        int capacity = queue.length;
        int head = 0;
        int tail = 0;
        writeLight(sourceChunk, world, height, startX, startY, startZ, emission);
        queue[tail++] = startX;
        queue[tail++] = startY;
        queue[tail++] = startZ;
        queue[tail++] = emission;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        while (head < tail) {
            int x = queue[head++];
            int y = queue[head++];
            int z = queue[head++];
            int light = queue[head++];

            if (light <= 1) {
                continue;
            }

            for (int[] offset : OFFSETS) {
                int nextX = x + offset[0];
                int nextY = y + offset[1];
                int nextZ = z + offset[2];

                if (nextY < height.minY() || nextY >= height.topY()) {
                    continue;
                }

                // World#getBlockState may call provideChunk for an unloaded neighbor.
                // During chunk population that re-enters generation and can mutate a
                // StructureStart while it is being iterated. Only inspect chunks that
                // are already loaded, while still allowing light across loaded borders.
                Chunk neighborChunk = getLoadedChunk(sourceChunk, world, nextX, nextZ);

                if (neighborChunk == null) {
                    continue;
                }

                pos.setPos(nextX, nextY, nextZ);
                IBlockState neighbor = neighborChunk.getBlockState(pos);
                int opacity = neighbor.getLightOpacity(world, pos);

                if (opacity >= 255) {
                    continue;
                }

                int target = light - 1 - opacity;

                if (target <= 0 || readLight(sourceChunk, world, height, nextX, nextY, nextZ) >= target) {
                    continue;
                }

                writeLight(sourceChunk, world, height, nextX, nextY, nextZ, target);

                if (tail + 4 > capacity) {
                    if (capacity >= QUEUE_MAX_INTS) {
                        return;
                    }

                    int nextCapacity = Math.min(capacity * 2, QUEUE_MAX_INTS);
                    int[] grown = new int[nextCapacity];
                    System.arraycopy(queue, 0, grown, 0, tail);
                    queue = grown;
                    capacity = nextCapacity;
                }

                queue[tail++] = nextX;
                queue[tail++] = nextY;
                queue[tail++] = nextZ;
                queue[tail++] = target;
            }
        }
    }

    private static int readLight(Chunk sourceChunk, World world, HeightContext height, int x, int y, int z) {
        int sectionIndex = height.toStorageIndex(y);

        if (sectionIndex < 0) {
            return 0;
        }

        Chunk chunk = getLoadedChunk(sourceChunk, world, x, z);

        if (chunk == null) {
            return 0;
        }

        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();

        if (sectionIndex >= sections.length) {
            return 0;
        }

        ExtendedBlockStorage section = sections[sectionIndex];

        return section == null || section == Chunk.NULL_BLOCK_STORAGE
            ? 0
            : section.getBlockLight(x & 15, y & 15, z & 15);
    }

    private static void writeLight(
        Chunk sourceChunk,
        World world,
        HeightContext height,
        int x,
        int y,
        int z,
        int value
    ) {
        int sectionIndex = height.toStorageIndex(y);

        if (sectionIndex < 0) {
            return;
        }

        Chunk chunk = getLoadedChunk(sourceChunk, world, x, z);

        if (chunk == null) {
            return;
        }

        ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();

        if (sectionIndex >= sections.length) {
            return;
        }

        ExtendedBlockStorage section = sections[sectionIndex];

        if (section == null || section == Chunk.NULL_BLOCK_STORAGE) {
            section = new ExtendedBlockStorage(y >> 4 << 4, world.provider.hasSkyLight());
            sections[sectionIndex] = section;
        }

        section.setBlockLight(x & 15, y & 15, z & 15, value);
    }

    private static Chunk getLoadedChunk(Chunk sourceChunk, World world, int x, int z) {
        return chunkAtBlock(
            sourceChunk.x,
            sourceChunk.z,
            x,
            z,
            sourceChunk,
            (chunkX, chunkZ) -> world.getChunkProvider().getLoadedChunk(chunkX, chunkZ)
        );
    }

    static <T> T chunkAtBlock(
        int sourceChunkX,
        int sourceChunkZ,
        int blockX,
        int blockZ,
        T sourceChunk,
        BiFunction<Integer, Integer, T> loadedChunkLookup
    ) {
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;

        return chunkX == sourceChunkX && chunkZ == sourceChunkZ
            ? sourceChunk
            : loadedChunkLookup.apply(chunkX, chunkZ);
    }
}
