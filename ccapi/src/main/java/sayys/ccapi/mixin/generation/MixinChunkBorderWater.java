package sayys.ccapi.mixin.generation;

import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.density.BorderWater;

/**
 * Seals caves opening beside water across the chunk borders a chunk's population crosses ({@code BorderWater}), just
 * before its generator populates it, and so before anything placed in population can let the water through. Changes
 * nothing in worlds where neither the underground density nor modern vanilla's carvers carve, since
 * {@code BorderWater#seal} then returns at once.
 *
 * <p>Not {@code PopulateChunkEvent.Pre}: that event fires inside each generator's own {@code populate}, which
 * generators of other mods need not fire, and after the generator has begun.</p>
 */
@Mixin(Chunk.class)
public abstract class MixinChunkBorderWater {
    @Inject(
        method = "populate(Lnet/minecraft/world/gen/IChunkGenerator;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/gen/IChunkGenerator;populate(II)V"),
        allow = 1
    )
    private void ccapi$sealBorderWater(IChunkGenerator generator, CallbackInfo ci) {
        Chunk chunk = (Chunk) (Object) this;

        BorderWater.seal(chunk.getWorld(), chunk.x, chunk.z);
    }
}
