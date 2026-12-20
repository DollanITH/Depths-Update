package sayys.ccapi.platform.height;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import sayys.ccapi.api.height.HeightLayout;

class HeightStoreTest {
    @Test
    void layoutsSurviveAFileRoundTrip(@TempDir Path directory) throws IOException {
        File file = directory.resolve("data").resolve(HeightStore.FILE_NAME + ".dat").toFile();
        HeightStore store = HeightStore.empty();

        store.lock(0, HeightLayout.of(-64, 384));
        store.lock(-1, new HeightLayout(-64, 320, 192));
        store.save(file);

        HeightStore loaded = HeightStore.load(file);

        assertEquals(store.layouts(), loaded.layouts());
        assertFalse(Files.exists(file.toPath().resolveSibling(file.getName() + ".tmp")));
    }

    @Test
    void savingKeepsThePreviousVersion(@TempDir Path directory) throws IOException {
        File file = directory.resolve(HeightStore.FILE_NAME + ".dat").toFile();
        HeightStore store = HeightStore.empty();

        store.lock(0, HeightLayout.of(-64, 384));
        store.save(file);

        assertFalse(HeightStore.previous(file).exists());

        store.lock(-1, new HeightLayout(-64, 320, 192));
        store.save(file);

        assertEquals(1, HeightStore.load(HeightStore.previous(file)).layouts().size());
        assertEquals(2, HeightStore.load(file).layouts().size());
    }

    @Test
    void aMissingFileIsAnEmptyStore(@TempDir Path directory) throws IOException {
        HeightStore loaded = HeightStore.load(directory.resolve("missing.dat").toFile());

        assertTrue(loaded.layouts().isEmpty());
        assertEquals(Optional.empty(), loaded.get(0));
    }

    @Test
    void aLockCannotChange() {
        HeightStore store = HeightStore.empty();
        store.lock(0, HeightLayout.of(-64, 384));
        store.lock(0, HeightLayout.of(-64, 384));

        assertThrows(IllegalStateException.class, () -> store.lock(0, HeightLayout.of(-128, 448)));
    }

    @Test
    void unknownVersionsAndInvalidLayoutsAreRejected() {
        NBTTagCompound future = HeightStore.empty().write();
        future.setInteger("Version", 99);

        assertThrows(IOException.class, () -> HeightStore.read(future));

        NBTTagCompound entry = new NBTTagCompound();
        entry.setInteger("Id", 0);
        entry.setInteger("MinY", 64);
        entry.setInteger("MaxY", 320);
        entry.setInteger("LogicalHeight", 256);

        NBTTagList dimensions = new NBTTagList();
        dimensions.appendTag(entry);

        NBTTagCompound invalid = HeightStore.empty().write();
        invalid.setTag("Dimensions", dimensions);

        assertThrows(IOException.class, () -> HeightStore.read(invalid));
    }

    @Test
    void storesWrittenByDepthsUpdate0113StillLoad() throws IOException {
        // Format written by 0.1.13: the exclusive top as MaxY.
        NBTTagCompound entry = new NBTTagCompound();
        entry.setInteger("Id", 0);
        entry.setInteger("MinY", -64);
        entry.setInteger("MaxY", 320);
        entry.setInteger("LogicalHeight", 384);

        NBTTagList dimensions = new NBTTagList();
        dimensions.appendTag(entry);

        NBTTagCompound root = new NBTTagCompound();
        root.setInteger("Version", 1);
        root.setTag("Dimensions", dimensions);

        assertEquals(Optional.of(HeightLayout.MODERN_OVERWORLD), HeightStore.read(root).get(0));
        assertEquals(
            320,
            HeightStore.read(root).write().getTagList("Dimensions", 10).getCompoundTagAt(0).getInteger("MaxY")
        );
        assertTrue(HeightStore.read(root).biomes3d().isEmpty());
    }

    @Test
    void dimensionsWith3dBiomesSurviveAFileRoundTrip(@TempDir Path directory) throws IOException {
        HeightStore store = HeightStore.empty();

        assertTrue(store.lockBiomes3d(0));
        assertFalse(store.lockBiomes3d(0));
        assertTrue(store.lockBiomes3d(-1));

        File file = directory.resolve("data/heights.dat").toFile();
        store.save(file);
        HeightStore loaded = HeightStore.load(file);

        assertTrue(loaded.hasBiomes3d(0));
        assertTrue(loaded.hasBiomes3d(-1));
        assertFalse(loaded.hasBiomes3d(1));
        assertEquals(2, loaded.write().getInteger("Version"));
    }
}
