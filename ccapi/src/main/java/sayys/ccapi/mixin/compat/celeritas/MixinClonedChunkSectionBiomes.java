package sayys.ccapi.mixin.compat.celeritas;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.taumc.celeritas.impl.world.cloned.ClonedChunkSection;

import sayys.ccapi.platform.biome.BiomeLookup;
import sayys.ccapi.platform.biome.SectionBiomeSnapshot;
import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Captures the per-block 3D biomes of a section when Celeritas copies it for meshing. Copies are made on the
 * main thread and read by mesh builders on other threads, which must not read the live chunk.
 */
@Mixin(value = ClonedChunkSection.class, remap = false)
public abstract class MixinClonedChunkSectionBiomes implements SectionBiomeSnapshot {
    @Unique
    private Biome @Nullable [] ccapi$blockBiomes;

    @Inject(method = "<init>(Lnet/minecraft/world/World;III)V", at = @At("RETURN"))
    private void ccapi$captureBiomes(World world, int sectionX, int sectionY, int sectionZ, CallbackInfo ci) {
        if (WorldBiomes.isEnabled(world)) {
            this.ccapi$blockBiomes = BiomeLookup.blockBiomes(
                world.getChunk(sectionX, sectionZ),
                sectionY,
                BiomeLookup.loaded(world)
            );
        }
    }

    @Override
    public Biome @Nullable [] ccapi$blockBiomes() {
        return this.ccapi$blockBiomes;
    }
}
