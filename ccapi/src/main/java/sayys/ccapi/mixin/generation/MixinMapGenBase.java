package sayys.ccapi.mixin.generation;

import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.MapGenBase;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.generation.ChunkDepthFill;

/**
 * Fills a chunk of a generator other than the vanilla Overworld generator below {@code y = 0} before the first map
 * generator runs on its buffer, so that 1.12.2's caves and ravines continue below {@code y = 0}.
 */
@Mixin(MapGenBase.class)
public abstract class MixinMapGenBase {
    @Inject(method = "generate", at = @At("HEAD"))
    private void ccapi$fillBeforeMapGen(World world, int x, int z, @Nullable ChunkPrimer primer, CallbackInfo ci) {
        ChunkDepthFill.beforeMapGen(world, x, z, primer);
    }
}
