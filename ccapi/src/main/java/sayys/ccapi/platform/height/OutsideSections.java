package sayys.ccapi.platform.height;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.Constants;

/**
 * Saved sections of chunks that lie outside the height their world loads with, kept unchanged so that saving the chunk
 * does not delete them. They come back once the world loads with a height that covers them again.
 *
 * <p>Locked layouts never shrink, so sections are only kept for saves that lost their lock, were edited by other
 * tools, or were written before layouts were locked. Chunks are read on Forge's chunk loading thread and written on
 * the server thread.</p>
 */
public final class OutsideSections {
    private static final String KEY_SECTIONS = "Sections";
    private static final Map<Chunk, NBTTagList> KEPT = new WeakHashMap<>();

    private OutsideSections() {}

    /**
     * Keeps the saved sections of a chunk that were not loaded.
     *
     * @param chunk the chunk
     * @param sections the section tags, as saved
     */
    public static void keep(Chunk chunk, NBTTagList sections) {
        synchronized (KEPT) {
            KEPT.put(chunk, sections);
        }
    }

    /**
     * Adds the kept sections of a chunk to its chunk tag, after vanilla wrote the loaded ones.
     *
     * @param chunk the chunk
     * @param level the chunk tag ({@code Level})
     */
    public static void write(Chunk chunk, NBTTagCompound level) {
        NBTTagList kept;

        synchronized (KEPT) {
            kept = KEPT.get(chunk);
        }

        if (kept == null) {
            return;
        }

        NBTTagList sections = level.getTagList(KEY_SECTIONS, Constants.NBT.TAG_COMPOUND);

        for (int i = 0; i < kept.tagCount(); i++) {
            sections.appendTag(kept.getCompoundTagAt(i).copy());
        }

        level.setTag(KEY_SECTIONS, sections);
    }
}
