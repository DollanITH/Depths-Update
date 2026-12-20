package sayys.ccapi.mixin.generation;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.density.AquiferFluidTicks;

/** After a chunk populates, the fluid its aquifer placed where it may flow gets its tick. */
@Mixin(Chunk.class)
public abstract class MixinChunkFluidTicks {
    @Inject(method = "populate(Lnet/minecraft/world/gen/IChunkGenerator;)V", at = @At("RETURN"))
    private void ccapi$tickAquiferFluid(IChunkGenerator generator, CallbackInfo ci) {
        Chunk chunk = (Chunk) (Object) this;
        AquiferFluidTicks.populated(chunk.getWorld(), chunk.x, chunk.z);
    }
}
