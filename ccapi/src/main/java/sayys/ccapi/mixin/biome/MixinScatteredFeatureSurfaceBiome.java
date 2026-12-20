package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Chooses the kind of a temple (desert, jungle, swamp, igloo) from the surface biome in worlds with 3D biomes,
 * instead of the biome at {@code y = 0}. The lookup is an argument of the delegating constructor call, before
 * the object exists, so the handler is static.
 */
@Mixin(MapGenScatteredFeature.Start.class)
public abstract class MixinScatteredFeatureSurfaceBiome {
    @WrapOperation(
        method = "<init>(Lnet/minecraft/world/World;Ljava/util/Random;II)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;"
        )
    )
    private static Biome ccapi$surfaceBiome(World world, BlockPos pos, Operation<Biome> original) {
        return WorldBiomes.isEnabled(world)
            ? WorldBiomes.getSurfaceBiome(world, pos.getX(), pos.getZ())
            : original.call(world, pos);
    }
}
