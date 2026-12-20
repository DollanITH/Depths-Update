package sayys.ccapi.platform.density;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.BlockStaticLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

/**
 * The fluid aquifers placed where it may flow, waiting for its chunk to populate, when the chunks around it exist.
 * Modern vanilla schedules a fluid tick for it; 1.12.2 does not tick fluid placed in a new chunk, so without this
 * it would stand still until a player disturbs it.
 *
 * <p>Saved with the dimension ({@code data/ccapi_aquifer_ticks.dat}), so that chunks generated before a restart
 * still let their fluid flow once they populate.</p>
 */
public final class AquiferFluidTicks {
    private static final String NAME = "ccapi_aquifer_ticks";
    private static final int MAX_WAITING_CHUNKS = 4096;
    private static final Map<World, Waiting> WAITING = new WeakHashMap<>();

    private AquiferFluidTicks() {}

    static void add(World world, int chunkX, int chunkZ, long[] positions) {
        synchronized (WAITING) {
            Waiting waiting = waiting(world);
            waiting.chunks.put(ChunkPos.asLong(chunkX, chunkZ), positions);
            waiting.markDirty();
        }
    }

    /**
     * Lets the waiting fluid of a chunk flow once it has populated. Called by Caves &amp; Cliffs API.
     *
     * @param world the world
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     */
    public static void populated(World world, int chunkX, int chunkZ) {
        long[] positions;

        synchronized (WAITING) {
            Waiting waiting = waiting(world);
            positions = waiting.chunks.remove(ChunkPos.asLong(chunkX, chunkZ));

            if (positions != null) {
                waiting.markDirty();
            }
        }

        if (positions == null) {
            return;
        }

        for (long packed : positions) {
            BlockPos pos = BlockPos.fromLong(packed);
            IBlockState state = world.getBlockState(pos);

            // Still fluid turns into flowing fluid and schedules its tick, as a neighbour change makes it do.
            if (state.getBlock() instanceof BlockStaticLiquid) {
                state.neighborChanged(world, pos, Blocks.AIR, pos);
            }
        }
    }

    /** The waiting chunks of a world's dimension, loaded from its save the first time. Called holding the lock. */
    private static Waiting waiting(World world) {
        return WAITING.computeIfAbsent(world, key -> {
            Waiting data = (Waiting) key.getPerWorldStorage().getOrLoadData(Waiting.class, NAME);

            if (data == null) {
                data = new Waiting(NAME);
                key.getPerWorldStorage().setData(NAME, data);
            }

            return data;
        });
    }

    /** The chunks of a dimension with fluid waiting to flow, and the positions of that fluid. */
    public static final class Waiting extends WorldSavedData {
        private static final String KEY_CHUNKS = "Chunks";
        private static final String KEY_CHUNK = "Chunk";
        private static final String KEY_POSITIONS = "Positions";

        // Chunks generated but never populated, as by pregenerators, keep at most this many waiting.
        private final Map<Long, long[]> chunks = new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, long[]> eldest) {
                return this.size() > MAX_WAITING_CHUNKS;
            }
        };

        /**
         * Creates empty data; called by the world's storage.
         *
         * @param name the name of the data
         */
        public Waiting(String name) {
            super(name);
        }

        @Override
        public void readFromNBT(NBTTagCompound nbt) {
            NBTTagList list = nbt.getTagList(KEY_CHUNKS, Constants.NBT.TAG_COMPOUND);

            synchronized (WAITING) {
                for (int entryIndex = 0; entryIndex < list.tagCount(); entryIndex++) {
                    NBTTagCompound entry = list.getCompoundTagAt(entryIndex);

                    int[] halves = entry.getIntArray(KEY_POSITIONS);
                    long[] positions = new long[halves.length / 2];

                    for (int index = 0; index < positions.length; index++) {
                        positions[index] = (long) halves[2 * index] << Integer.SIZE | Integer.toUnsignedLong(
                            halves[2 * index + 1]
                        );
                    }

                    this.chunks.put(entry.getLong(KEY_CHUNK), positions);
                }
            }
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound compound) {
            NBTTagList list = new NBTTagList();

            synchronized (WAITING) {
                this.chunks.forEach((chunk, positions) -> {
                    NBTTagCompound entry = new NBTTagCompound();
                    entry.setLong(KEY_CHUNK, chunk);
                    int[] halves = new int[positions.length * 2];

                    for (int index = 0; index < positions.length; index++) {
                        halves[2 * index] = (int) (positions[index] >>> Integer.SIZE);
                        halves[2 * index + 1] = (int) positions[index];
                    }

                    // 1.12.2's long array tag has no getter, so positions are saved as pairs of ints.
                    entry.setIntArray(KEY_POSITIONS, halves);
                    list.appendTag(entry);
                });
            }

            compound.setTag(KEY_CHUNKS, list);

            return compound;
        }
    }
}
