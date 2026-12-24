package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomePlains;
import net.minecraft.world.biome.BiomeSavanna;
import net.minecraft.world.biome.BiomeTaiga;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Plains, savannas and taigas draw the height of their double plants with {@code nextInt(height + 32)}, which fails
 * for a column whose surface lies below {@code y = -32}. Their random Y is measured from zero, so both the range and
 * the generated position are shifted by the world's minimum Y in extended worlds.
 */
@Mixin({BiomePlains.class, BiomeSavanna.class, BiomeTaiga.class})
public abstract class MixinBiomePlantBounds {
    /** The range vanilla adds to the surface height it draws plants below. */
    @Unique
    private static final int ccapi$VANILLA_PLANT_RANGE = 32;

    @Definition(
        id = "getHeight",
        method = "Lnet/minecraft/world/World;getHeight(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"
    )
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getHeight(?).getY() + 32")
    @ModifyExpressionValue(method = "decorate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$plantBound(int original, @Local(argsOnly = true) World world) {
        return Math.max(original - HeightManager.get(world).minY(), ccapi$VANILLA_PLANT_RANGE);
    }

    /** The vanilla random Y is measured upward from zero; anchor it at the world's minimum Y. */
    @ModifyArg(
        method = "decorate",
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
