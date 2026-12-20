package sayys.ccapi.platform.biome;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.Constants;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.biome.QuartContainer;
import sayys.ccapi.core.biome.QuartNbt;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Saves and loads the quart biomes of chunks.
 *
 * <p>Stored under {@code CCAPI.Biomes} of the chunk tag, as a list of sections in the form of
 * {@link QuartNbt}. 1.12.2 saves only non-empty block sections, so biomes keep a list of their own. The vanilla
 * {@code Biomes} tag keeps the 2D surface biomes, so worlds stay readable without Caves & Cliffs API.</p>
 */
public final class ChunkBiomeNbt {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final String KEY_ROOT = "CCAPI";
    private static final String KEY_BIOMES = "Biomes";

    /** Unknown biome names already reported; a removed biome mod would otherwise report every chunk. */
    private static final Set<String> UNKNOWN = ConcurrentHashMap.newKeySet();

    private ChunkBiomeNbt() {}

    /**
     * Writes the quart biomes of a chunk into its chunk tag.
     *
     * @param chunk the chunk
     * @param level the chunk tag ({@code Level})
     */
    public static void write(Chunk chunk, NBTTagCompound level) {
        QuartContainer<Biome>[] sections = ChunkBiomes.sections(chunk);

        if (sections == null) {
            return;
        }

        HeightContext height = HeightManager.get(chunk.getWorld());
        NBTTagList list = new NBTTagList();

        for (int index = 0; index < sections.length; index++) {
            NBTTagCompound entry = QuartNbt.write(
                height.minSection() + index,
                sections[index],
                biome -> String.valueOf(biome.getRegistryName())
            );

            if (entry != null) {
                list.appendTag(entry);
            }
        }

        NBTTagCompound root = level.getCompoundTag(KEY_ROOT);
        root.setTag(KEY_BIOMES, list);
        level.setTag(KEY_ROOT, root);
    }

    /**
     * Restores the quart biomes of a chunk from its chunk tag. Quarts without saved data, as in chunks saved
     * before 3D biomes were enabled, are filled from the 2D biome array, as modern vanilla upgraded chunks to
     * 3D biomes.
     *
     * @param chunk the chunk, with its 2D biome array already read
     * @param level the chunk tag ({@code Level})
     */
    public static void read(Chunk chunk, NBTTagCompound level) {
        QuartContainer<Biome>[] sections = ChunkBiomes.sections(chunk);

        if (sections == null) {
            return;
        }

        HeightContext height = HeightManager.get(chunk.getWorld());
        NBTTagList list = level.getCompoundTag(KEY_ROOT).getTagList(KEY_BIOMES, Constants.NBT.TAG_COMPOUND);

        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int sectionY = QuartNbt.sectionY(entry);

            if (sectionY >= height.minSection() && sectionY <= height.maxSection()) {
                QuartNbt.read(
                    entry,
                    sections[sectionY - height.minSection()],
                    name -> Biome.REGISTRY.getObject(new ResourceLocation(name)),
                    name -> {
                        if (UNKNOWN.add(name)) {
                            LOGGER.warn(
                                "Unknown biome {} in chunk [{}, {}], using the column biomes instead; further chunks"
                                    + " with it are not reported",
                                name,
                                chunk.x,
                                chunk.z
                            );
                        }
                    }
                );
            }
        }

        ChunkBiomes.fillUnsetFromColumns(chunk);
    }
}
