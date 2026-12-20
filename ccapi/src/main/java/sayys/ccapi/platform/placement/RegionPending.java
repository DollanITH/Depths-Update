package sayys.ccapi.platform.placement;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

/**
 * The chunks of a dimension whose region features have still to generate, saved with the dimension
 * ({@code data/ccapi_region_features.dat}), so that chunks left at the edge of the loaded world get them after a
 * restart, and never twice.
 */
public final class RegionPending extends WorldSavedData {
    private static final String NAME = "ccapi_region_features";

    private final Set<Long> chunks = new HashSet<>();

    /**
     * Creates empty data; called by the world's storage.
     *
     * @param name the name of the data
     */
    public RegionPending(String name) {
        super(name);
    }

    /** The pending chunks of a world's dimension. */
    static RegionPending of(World world) {
        RegionPending data = (RegionPending) world.getPerWorldStorage().getOrLoadData(RegionPending.class, NAME);

        if (data == null) {
            data = new RegionPending(NAME);
            world.getPerWorldStorage().setData(NAME, data);
        }

        return data;
    }

    void add(int chunkX, int chunkZ) {
        if (this.chunks.add(ChunkPos.asLong(chunkX, chunkZ))) {
            this.markDirty();
        }
    }

    boolean contains(int chunkX, int chunkZ) {
        return this.chunks.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    boolean remove(int chunkX, int chunkZ) {
        boolean removed = this.chunks.remove(ChunkPos.asLong(chunkX, chunkZ));

        if (removed) {
            this.markDirty();
        }

        return removed;
    }

    void clear() {
        if (!this.chunks.isEmpty()) {
            this.chunks.clear();
            this.markDirty();
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        int[] pairs = nbt.getIntArray("chunks");

        for (int i = 0; i + 1 < pairs.length; i += 2) {
            this.chunks.add(ChunkPos.asLong(pairs[i], pairs[i + 1]));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        int[] pairs = new int[this.chunks.size() * 2];
        int i = 0;

        for (long chunk : this.chunks) {
            pairs[i++] = (int) chunk;
            pairs[i++] = (int) (chunk >>> 32);
        }

        compound.setIntArray("chunks", pairs);

        return compound;
    }
}
