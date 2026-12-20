package sayys.ccapi.mixin.placement;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.placement.FeaturePopulator;
import sayys.ccapi.platform.placement.RegionFeatures;

/**
 * Generates registered features around the population of a chunk by its generator: the steps before structures
 * first, the others after it and before the {@code IWorldGenerator}s of other mods. The same for every generator,
 * vanilla or modded. After every chunk load, region features run where a chunk's neighbours are all loaded. Border
 * water is sealed before, by a Mixin of the {@code generation} module on the same call.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkPopulate {
    @WrapOperation(
        method = "populate(Lnet/minecraft/world/gen/IChunkGenerator;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/IChunkGenerator;populate(II)V")
    )
    private void ccapi$placeFeatures(IChunkGenerator generator, int x, int z, Operation<Void> original) {
        Chunk chunk = (Chunk) (Object) this;

        FeaturePopulator.populate(chunk.getWorld(), x, z, true);
        original.call(generator, x, z);
        FeaturePopulator.populate(chunk.getWorld(), x, z, false);
    }

    /** After every chunk load, the chunks around it whose neighbours are now all loaded get their region features. */
    @Inject(
        method = "populate(Lnet/minecraft/world/chunk/IChunkProvider;Lnet/minecraft/world/gen/IChunkGenerator;)V",
        at = @At("RETURN")
    )
    private void ccapi$placeRegionFeatures(IChunkProvider provider, IChunkGenerator generator, CallbackInfo ci) {
        Chunk chunk = (Chunk) (Object) this;

        if (!chunk.getWorld().isRemote) {
            RegionFeatures.loaded(chunk.getWorld(), chunk.x, chunk.z);
        }
    }
}
