package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.MapGenCaves;
import net.minecraft.world.gen.MapGenRavine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Gives the vanilla cave and ravine carvers the surface biome of the column in worlds with 3D biomes. They
 * look up the biome at {@code y = 0} to know the column's top and filler blocks, which with 3D biomes is the
 * biome at that height.
 *
 * <p>Every {@code World#getBiome} call of these classes is such a column lookup. Where the calls sit differs
 * between Cleanroom versions (1.12.2 and Cleanroom 0.6 have one in {@code isTopBlock} and one in {@code digBlock},
 * the ravine of Cleanroom 0.7 only one of them), so all of them are wrapped, and each class must have one.</p>
 */
@Mixin({MapGenCaves.class, MapGenRavine.class})
public abstract class MixinCarverSurfaceBiome {
    @WrapOperation(
        method = "*",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getBiome(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;"
        )
    )
    private Biome ccapi$surfaceBiome(World world, BlockPos pos, Operation<Biome> original) {
        return WorldBiomes.isEnabled(world)
            ? WorldBiomes.getSurfaceBiome(world, pos.getX(), pos.getZ())
            : original.call(world, pos);
    }
}
