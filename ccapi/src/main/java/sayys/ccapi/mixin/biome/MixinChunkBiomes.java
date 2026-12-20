package sayys.ccapi.mixin.biome;

import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.core.biome.QuartContainer;
import sayys.ccapi.platform.biome.ChunkBiomeHolder;
import sayys.ccapi.platform.biome.WorldBiomes;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Gives every chunk of a world with 3D biomes one quart biome container per section, independent of the
 * block storages, which are absent for empty sections.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkBiomes implements ChunkBiomeHolder {
    @Unique
    private QuartContainer<Biome> @Nullable [] ccapi$biomeSections;

    @Inject(method = "<init>(Lnet/minecraft/world/World;II)V", at = @At("RETURN"))
    @SuppressWarnings("unchecked")
    private void ccapi$allocateBiomeSections(World world, int x, int z, CallbackInfo ci) {
        if (!WorldBiomes.isEnabled(world)) {
            return;
        }

        QuartContainer<Biome>[] sections = new QuartContainer[HeightManager.get(world).height() >> 4];

        for (int index = 0; index < sections.length; index++) {
            sections[index] = new QuartContainer<>();
        }

        this.ccapi$biomeSections = sections;
    }

    @Override
    public QuartContainer<Biome> @Nullable [] ccapi$biomeSections() {
        return this.ccapi$biomeSections;
    }
}
