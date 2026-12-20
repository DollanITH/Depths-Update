package sayys.ccapi.mixin.generation;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.ChunkPrimer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import sayys.ccapi.core.BedrockFilter;
import sayys.ccapi.platform.generation.GenerationMarks;
import sayys.ccapi.platform.generation.PrimerTop;

/**
 * A generation buffer carries the generation steps that ran on it ({@code GenerationMarks}) and its highest written Y
 * ({@code PrimerTop}), and drops vanilla bedrock where a generator's own floor or ceiling is replaced
 * ({@code BedrockFilter}). Changes nothing while no filter is started, which only the generation of a chunk does, and
 * the marks change nothing of the buffer's blocks.
 *
 * <p>Priority 2000 applies the {@code setBlockState} wrapper after other mods' {@code ChunkPrimer} Mixins at the default
 * 1000, such as RoughlyEnoughIDs', so that it wraps what they inject. The {@code height} module's
 * {@code MixinChunkPrimer} at the same priority patches other members.</p>
 */
@Mixin(value = ChunkPrimer.class, priority = 2000)
public abstract class MixinChunkPrimerGeneration implements GenerationMarks, PrimerTop {
    @Unique
    private int ccapi$generationMarks;

    @Unique
    private int ccapi$highestWrittenY = Integer.MIN_VALUE;

    @Override
    public int ccapi$highestWrittenY() {
        return this.ccapi$highestWrittenY;
    }

    @Override
    public int ccapi$generationMarks() {
        return this.ccapi$generationMarks;
    }

    @Override
    public void ccapi$addGenerationMarks(int marks) {
        this.ccapi$generationMarks |= marks;
    }

    @WrapMethod(method = "setBlockState")
    private void ccapi$writeBlock(int x, int y, int z, @Nullable IBlockState state, Operation<Void> original) {
        this.ccapi$highestWrittenY = Math.max(this.ccapi$highestWrittenY, y);

        if (state != null && state.getBlock() == Blocks.BEDROCK && BedrockFilter.filters(y)) {
            return;
        }

        original.call(x, y, z, state);
    }
}
