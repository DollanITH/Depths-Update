package sayys.ccapi.mixin.generation;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Random;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeDecorator;
import net.minecraft.world.gen.ChunkGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.underground.Springs;
import sayys.ccapi.platform.underground.VanillaNumbers;

/**
 * Ores, stone blobs and springs of vanilla's biome decorator with the numbers of the world's policy. The decorator
 * builds its generator settings for every chunk it decorates; settings left {@code auto} keep the world's own values.
 */
@Mixin(BiomeDecorator.class)
public abstract class MixinBiomeDecoratorNumbers {
    @Shadow
    public BlockPos chunkPos;

    @WrapOperation(
        method = "decorate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/ChunkGeneratorSettings$Factory;build()Lnet/minecraft/world/gen/ChunkGeneratorSettings;"
        )
    )
    private ChunkGeneratorSettings ccapi$policyNumbers(
        ChunkGeneratorSettings.Factory factory,
        Operation<ChunkGeneratorSettings> original,
        @Local(argsOnly = true) World world
    ) {
        VanillaNumbers.apply(factory, world);

        return original.call(factory);
    }

    /** Springs with the policy's numbers and heights, in place of vanilla's, unless the policy leaves them as they are. */
    @ModifyExpressionValue(
        method = "genDecorations",
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/biome/BiomeDecorator;generateFalls:Z")
    )
    private boolean ccapi$policySprings(
        boolean original,
        @Local(argsOnly = true) World world,
        @Local(argsOnly = true) Random random
    ) {
        if (!original || Springs.areVanilla(world)) {
            return original;
        }

        Springs.place(world, random, this.chunkPos);

        return false;
    }
}
