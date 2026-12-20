package sayys.ccapi.mixin.generation;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sayys.ccapi.platform.generation.GenerationMarks;

/**
 * A chunk carries the generation steps that ran on the buffer it was built from ({@code GenerationMarks}), so that the
 * steps after generation run only where they are still due, and {@code /ccapi generator} can show them. Changes
 * nothing of the chunk's blocks.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkMarks implements GenerationMarks {
    @Unique
    private int ccapi$generationMarks;

    @Override
    public int ccapi$generationMarks() {
        return this.ccapi$generationMarks;
    }

    @Override
    public void ccapi$addGenerationMarks(int marks) {
        this.ccapi$generationMarks |= marks;
    }

    @Inject(
        method = "<init>(Lnet/minecraft/world/World;Lnet/minecraft/world/chunk/ChunkPrimer;II)V",
        at = @At("RETURN")
    )
    private void ccapi$copyMarks(World world, ChunkPrimer primer, int x, int z, CallbackInfo ci) {
        this.ccapi$generationMarks |= GenerationMarks.of(primer);
    }
}
