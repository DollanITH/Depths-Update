package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeForest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.platform.height.HeightManager;

/** Forests draw the height of their double plants as plains do; see {@link MixinBiomePlantBounds}. */
@Mixin(BiomeForest.class)
public abstract class MixinBiomeForestPlantBounds {
    /** The range vanilla adds to the surface height it draws plants below. */
    @Unique
    private static final int ccapi$VANILLA_PLANT_RANGE = 32;

    @Definition(
        id = "getHeight",
        method = "Lnet/minecraft/world/World;getHeight(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"
    )
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getHeight(?).getY() + 32")
    @ModifyExpressionValue(method = "addDoublePlants", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$plantBound(int original, @Local(argsOnly = true) World world) {
        return Math.max(original - HeightManager.get(world).minY(), ccapi$VANILLA_PLANT_RANGE);
    }

    @ModifyArg(
        method = "addDoublePlants",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/gen/feature/WorldGenDoublePlant;generate(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;)Z"
        ),
        index = 2
    )
    private BlockPos ccapi$plantY(BlockPos pos, @Local(argsOnly = true) World world) {
        return pos.add(0, HeightManager.get(world).minY(), 0);
    }
}
