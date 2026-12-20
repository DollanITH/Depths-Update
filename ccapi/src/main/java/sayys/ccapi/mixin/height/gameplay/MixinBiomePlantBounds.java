package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.biome.BiomePlains;
import net.minecraft.world.biome.BiomeSavanna;
import net.minecraft.world.biome.BiomeTaiga;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Plains, savannas and taigas draw the height of their double plants with {@code nextInt(height + 32)}, which fails
 * for a column whose surface lies below {@code y = -32}. They keep drawing as for a surface at {@code y = 0}.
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
    private int ccapi$plantBound(int original) {
        return Math.max(original, ccapi$VANILLA_PLANT_RANGE);
    }
}
