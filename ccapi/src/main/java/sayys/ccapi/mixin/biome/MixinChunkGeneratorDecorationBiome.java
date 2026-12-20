package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorEnd;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.ChunkGeneratorHell;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Decorates chunks of worlds with 3D biomes with the biome at their surface. The vanilla generators pick the
 * decoration biome with {@code getBiome} at {@code y = 0}, which with 3D biomes is the biome at that height,
 * not the one the surface shows.
 */
@Mixin({ChunkGeneratorOverworld.class, ChunkGeneratorHell.class, ChunkGeneratorEnd.class, ChunkGeneratorFlat.class})
public abstract class MixinChunkGeneratorDecorationBiome {
    @WrapOperation(
        method = "populate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;"
        )
    )
    private Biome ccapi$decorateWithSurfaceBiome(World world, BlockPos pos, Operation<Biome> original) {
        return WorldBiomes.isEnabled(world)
            ? WorldBiomes.getSurfaceBiome(world, pos.getX(), pos.getZ())
            : original.call(world, pos);
    }
}
