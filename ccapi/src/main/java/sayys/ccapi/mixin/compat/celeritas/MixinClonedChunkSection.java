package sayys.ccapi.mixin.compat.celeritas;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSection;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Celeritas copies the section it meshes as {@code getChunkSection(chunk, sectionY)}; the section is read at its
 * storage index in the chunk's world, and sections outside the world are empty.
 */
@Mixin(value = ClonedChunkSection.class, remap = false)
public class MixinClonedChunkSection {
    @WrapMethod(method = "getChunkSection")
    private static ExtendedBlockStorage ccapi$fixGetChunkSection(
        Chunk chunk,
        int y,
        Operation<ExtendedBlockStorage> original
    ) {
        var storageArray = chunk.getBlockStorageArray();
        int storageIndex = HeightManager.get(chunk.getWorld()).sectionToStorageIndex(y);

        return storageIndex >= 0 && storageIndex < storageArray.length ? storageArray[storageIndex] : null;
    }
}
