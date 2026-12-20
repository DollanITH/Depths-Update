package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The height bounds of a chunk cache's light lookups, as chunk rendering reads them: the bottom and the top of the
 * world instead of {@code 0} and {@code 256}. Between them vanilla's code runs unchanged, including its neighbour
 * brightness and its answer for sky light in worlds without a sky; worlds of vanilla height keep vanilla's bounds.
 */
@Mixin(ChunkCache.class)
public abstract class MixinChunkCacheLighting {
    @Shadow
    protected World world;

    /** {@code pos.getY() >= 0} of {@code getLightFor} and {@code getLightForExt}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(
        method = {"getLightFor", "getLightForExt"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2
    )
    private int ccapi$lightMinY(int original) {
        return HeightManager.getMinY(this.world);
    }

    /** {@code pos.getY() < 256} of {@code getLightFor} and {@code getLightForExt}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(256)")
    @ModifyExpressionValue(
        method = {"getLightFor", "getLightForExt"},
        at = @At("MIXINEXTRAS:EXPRESSION"),
        require = 2,
        allow = 2
    )
    private int ccapi$lightTopY(int original) {
        return HeightManager.getTopY(this.world);
    }
}
