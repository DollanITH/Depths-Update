package sayys.ccapi.mixin.generation;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.density.ChunkCarving;
import sayys.ccapi.platform.generation.ChunkCompletion;
import sayys.ccapi.platform.generation.ChunkGenContext;
import sayys.ccapi.platform.generation.ChunkFacts;
import sayys.ccapi.platform.generation.ChunkSteps;

/**
 * The call that generates a chunk, for every generator: Caves &amp; Cliffs API completes the chunk around it
 * ({@code ChunkCompletion}), and carvers share their state only while it runs. Region features mark the chunk from a
 * Mixin of the {@code placement} module on the same call.
 */
@Mixin(ChunkProviderServer.class)
public class MixinChunkProviderServer {
    @Shadow
    @Final
    private WorldServer world;

    @WrapOperation(
        method = "provideChunk(II)Lnet/minecraft/world/chunk/Chunk;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/IChunkGenerator;generateChunk(II)Lnet/minecraft/world/chunk/Chunk;"
        ),
        allow = 1
    )
    private Chunk ccapi$onGenerateChunk(IChunkGenerator generator, int x, int z, Operation<Chunk> original) {
        ChunkGenContext.push(this.world);

        try {
        // Carvers share the state of a chunk only while it generates, never one left by an earlier generation.
        ChunkCarving.discard();

        Chunk chunk;

        try {
            ChunkFacts facts = ChunkFacts.of(this.world, generator);
            ChunkSteps.Filter filter = ChunkCompletion.beginGenerating(facts);

            try {
                chunk = original.call(generator, x, z);
            } finally {
                ChunkCompletion.endGenerating(filter);
            }

            if (chunk != null) {
                ChunkCompletion.afterGenerating(this.world, x, z, chunk, facts);
            }
        } finally {
            ChunkCarving.end();
        }

        return chunk;
        } finally {
            ChunkGenContext.pop();
        }
    }
}
