package sayys.ccapi.platform.height;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.Layouts;

/**
 * Height layouts locked in a world save, by dimension id, and the dimensions that use 3D biomes.
 *
 * <p>Stored in the world's {@code data} directory, next to vanilla's map and village data.</p>
 */
public final class HeightStore {
    /** Name of the file in the world's {@code data} directory, without extension. */
    public static final String FILE_NAME = "ccapi_heights";

    private static final int FORMAT_VERSION = 2;
    private static final int FIRST_FORMAT_VERSION = 1;
    private static final String KEY_VERSION = "Version";
    private static final String KEY_DIMENSIONS = "Dimensions";
    private static final String KEY_ID = "Id";
    private static final String KEY_MIN_Y = "MinY";
    private static final String KEY_MAX_Y = "MaxY";
    private static final String KEY_LOGICAL_HEIGHT = "LogicalHeight";
    private static final String KEY_BIOMES_3D = "Biomes3D";

    private final Map<Integer, HeightLayout> layouts;
    private final Set<Integer> biomes3d;

    private HeightStore(Map<Integer, HeightLayout> layouts, Set<Integer> biomes3d) {
        this.layouts = layouts;
        this.biomes3d = biomes3d;
    }

    /** Creates an empty store. */
    public static HeightStore empty() {
        return new HeightStore(new HashMap<>(), new TreeSet<>());
    }

    /**
     * Returns the locked layout of a dimension.
     *
     * @param dimensionId the dimension id
     * @return the layout, if locked
     */
    public Optional<HeightLayout> get(int dimensionId) {
        return Optional.ofNullable(this.layouts.get(dimensionId));
    }

    /**
     * Locks the layout of a dimension.
     *
     * @param dimensionId the dimension id
     * @param layout the layout
     * @throws IllegalStateException if the dimension is already locked to a different layout
     */
    public void lock(int dimensionId, HeightLayout layout) {
        HeightLayout existing = this.layouts.putIfAbsent(dimensionId, layout);

        if (existing != null && !existing.equals(layout)) {
            throw new IllegalStateException("Dimension " + dimensionId + " is already locked to " + existing);
        }
    }

    /** Returns all locked layouts by dimension id. */
    public Map<Integer, HeightLayout> layouts() {
        return Map.copyOf(this.layouts);
    }

    /**
     * Tests whether a dimension has used 3D biomes in this world.
     *
     * @param dimensionId the dimension id
     * @return {@code true} if its chunks are saved with 3D biomes
     */
    public boolean hasBiomes3d(int dimensionId) {
        return this.biomes3d.contains(dimensionId);
    }

    /**
     * Records that a dimension uses 3D biomes.
     *
     * @param dimensionId the dimension id
     * @return {@code true} if it was not recorded before
     */
    public boolean lockBiomes3d(int dimensionId) {
        return this.biomes3d.add(dimensionId);
    }

    /** Returns the dimensions that use 3D biomes. */
    public Set<Integer> biomes3d() {
        return Set.copyOf(this.biomes3d);
    }

    /** Serializes the store. */
    public NBTTagCompound write() {
        NBTTagList dimensions = new NBTTagList();

        this.layouts.forEach((id, layout) -> {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger(KEY_ID, id);
            entry.setInteger(KEY_MIN_Y, layout.minY());
            entry.setInteger(KEY_MAX_Y, Layouts.topY(layout));
            entry.setInteger(KEY_LOGICAL_HEIGHT, layout.logicalHeight());
            dimensions.appendTag(entry);
        });

        NBTTagCompound root = new NBTTagCompound();
        root.setInteger(KEY_VERSION, FORMAT_VERSION);
        root.setTag(KEY_DIMENSIONS, dimensions);
        root.setIntArray(KEY_BIOMES_3D, this.biomes3d.stream().mapToInt(Integer::intValue).toArray());

        return root;
    }

    /**
     * Deserializes a store.
     *
     * @param root the NBT representation
     * @return the store
     * @throws IOException if the data is from an unknown version or holds a layout that cannot be stored
     */
    public static HeightStore read(NBTTagCompound root) throws IOException {
        int version = root.getInteger(KEY_VERSION);

        if (version < FIRST_FORMAT_VERSION || version > FORMAT_VERSION) {
            throw new IOException("Unsupported height store version " + version);
        }

        Map<Integer, HeightLayout> layouts = new HashMap<>();
        NBTTagList dimensions = root.getTagList(KEY_DIMENSIONS, Constants.NBT.TAG_COMPOUND);

        for (int i = 0; i < dimensions.tagCount(); i++) {
            NBTTagCompound entry = dimensions.getCompoundTagAt(i);
            int minY = entry.getInteger(KEY_MIN_Y);
            int maxY = entry.getInteger(KEY_MAX_Y);

            try {
                HeightContext.checkSections(minY, maxY);
                layouts.put(
                    entry.getInteger(KEY_ID),
                    Layouts.fromTop(minY, maxY, entry.getInteger(KEY_LOGICAL_HEIGHT))
                );
            } catch (IllegalArgumentException e) {
                throw new IOException("Invalid height layout of dimension " + entry.getInteger(KEY_ID), e);
            }
        }

        Set<Integer> biomes3d = new TreeSet<>();

        for (int dimensionId : root.getIntArray(KEY_BIOMES_3D)) {
            biomes3d.add(dimensionId);
        }

        return new HeightStore(layouts, biomes3d);
    }

    /**
     * Loads a store from a compressed NBT file.
     *
     * @param file the file
     * @return the store, empty if the file does not exist
     * @throws IOException if the file cannot be read or is invalid
     */
    public static HeightStore load(File file) throws IOException {
        if (!file.isFile()) {
            return empty();
        }

        try (InputStream in = Files.newInputStream(file.toPath())) {
            return read(CompressedStreamTools.readCompressed(in));
        }
    }

    /**
     * Saves the store to a compressed NBT file, atomically replacing an existing one, which is kept as
     * {@linkplain #previous(File) its previous version}, as vanilla keeps {@code level.dat_old}.
     *
     * @param file the file
     * @throws IOException if the file cannot be written
     */
    public void save(File file) throws IOException {
        Path target = file.toPath();
        Files.createDirectories(target.toAbsolutePath().getParent());
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");

        try (OutputStream out = Files.newOutputStream(temporary)) {
            CompressedStreamTools.writeCompressed(this.write(), out);
        }

        if (Files.isRegularFile(target)) {
            Files.copy(target, previous(file).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }

        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /**
     * Returns where the version of a store before its last save is kept.
     *
     * @param file the store's file
     * @return the file of the previous version
     */
    public static File previous(File file) {
        return new File(file.getPath() + "_old");
    }
}
