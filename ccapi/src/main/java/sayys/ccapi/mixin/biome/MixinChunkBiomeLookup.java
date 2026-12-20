package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import sayys.ccapi.platform.biome.BiomeLookup;
import sayys.ccapi.platform.biome.ChunkBiomes;

/**
 * Looks up the biomes of chunks with 3D biomes per block, which {@code World#getBiome}, the F3 screen and
 * everything built on them use.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkBiomeLookup {
    @Shadow
    @Final
    private World world;

    @WrapMethod(method = "getBiome")
    private Biome ccapi$lookUp3dBiome(BlockPos pos, BiomeProvider provider, Operation<Biome> original) {
        Chunk chunk = (Chunk) (Object) this;

        if (ChunkBiomes.sections(chunk) != null) {
            return BiomeLookup.getBiome(chunk, pos, BiomeLookup.loaded(this.world));
        }

        return original.call(pos, provider);
    }
}
