package sayys.ccapi.mixin.compat.celeritas;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.world.chunk.Chunk;
import org.embeddedt.embeddium.impl.gl.device.CommandList;
import org.embeddedt.embeddium.impl.render.chunk.RenderPassConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.taumc.celeritas.impl.render.terrain.VintageRenderSectionManager;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Celeritas' section manager covers the sections of the extended world, and tests whether a section is empty at its
 * storage index; sections outside the world count as empty.
 */
@Mixin(value = VintageRenderSectionManager.class, remap = false)
public class MixinVintageRenderSectionManager {
    @Shadow
    private WorldClient world;

    /**
     * Gives Celeritas' section manager the section range of the extended world: its {@code create}
     * passes the vanilla range {@code 0} (inclusive) to {@code 16} (exclusive).
     */
    @WrapOperation(
        method = "create",
        at = @At(value = "NEW", target = "org/taumc/celeritas/impl/render/terrain/VintageRenderSectionManager")
    )
    private static VintageRenderSectionManager ccapi$extendedSectionRange(
        RenderPassConfiguration<?> passes,
        WorldClient world,
        int renderDistance,
        CommandList commandList,
        int minSection,
        int maxSection,
        Operation<VintageRenderSectionManager> original
    ) {
        HeightContext height = HeightManager.get(world);

        if (height.isExtended()) {
            return original.call(
                passes,
                world,
                renderDistance,
                commandList,
                height.minSection(),
                height.maxSection() + 1
            );
        }

        return original.call(passes, world, renderDistance, commandList, minSection, maxSection);
    }

    @WrapMethod(method = "isSectionVisuallyEmpty")
    private boolean ccapi$fixIsSectionVisuallyEmpty(int x, int y, int z, Operation<Boolean> original) {
        Chunk chunk = this.world.getChunk(x, z);

        if (chunk.isEmpty()) {
            return true;
        }

        HeightContext height = HeightManager.get(this.world);
        var array = chunk.getBlockStorageArray();
        int storageIndex = height.sectionToStorageIndex(y);

        if (storageIndex < 0 || storageIndex >= array.length) {
            return true;
        }

        return array[storageIndex] == Chunk.NULL_BLOCK_STORAGE || array[storageIndex].isEmpty();
    }
}
