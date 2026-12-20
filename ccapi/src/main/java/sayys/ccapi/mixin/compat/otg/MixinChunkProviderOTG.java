package sayys.ccapi.mixin.compat.otg;

import com.pg85.otg.common.LocalWorld;
import com.pg85.otg.forge.generator.ForgeChunkBuffer;
import com.pg85.otg.forge.world.ForgeWorld;
import com.pg85.otg.generator.ChunkBuffer;
import com.pg85.otg.generator.ChunkProviderOTG;
import com.pg85.otg.util.ChunkCoordinate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.generation.ChunkDepthFill;

/**
 * OTG's carvers are its own, not map generators, so the depth fill before carving does not reach them: the chunk is
 * filled below {@code y = 0} right after OTG's terrain, before its caves and ravines.
 */
@Mixin(value = ChunkProviderOTG.class, remap = false)
public abstract class MixinChunkProviderOTG {
    @Shadow(remap = false)
    @Final
    private LocalWorld localWorld;

    @Inject(
        method = "generate",
        at = @At(
            value = "INVOKE",
            target = "Lcom/pg85/otg/generator/ChunkProviderOTG;generateTerrainA(IILcom/pg85/otg/generator/ChunkBuffer;)Z",
            shift = At.Shift.AFTER
        ),
        remap = false
    )
    private void ccapi$fillBeforeCarving(ChunkBuffer chunkBuffer, CallbackInfo ci) {
        if (this.localWorld instanceof ForgeWorld world && chunkBuffer instanceof ForgeChunkBuffer buffer) {
            ChunkCoordinate chunk = chunkBuffer.getChunkCoordinate();
            ChunkDepthFill.beforeMapGen(
                world.getWorld(),
                chunk.getChunkX(),
                chunk.getChunkZ(),
                buffer.getChunkPrimer()
            );
        }
    }
}
