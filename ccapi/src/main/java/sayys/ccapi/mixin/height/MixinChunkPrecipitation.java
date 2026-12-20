package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.platform.height.HeightManager;

/**
 * The precipitation surface of a column searches down to the bottom of the world, so that rain, snow and lightning
 * reach shafts below {@code y = 0}.
 */
@Mixin(Chunk.class)
public abstract class MixinChunkPrecipitation {
    @Shadow
    @Final
    private World world;

    @Unique
    private HeightContext ccapi$height() {
        return HeightManager.get(this.world);
    }

    @Unique
    private boolean ccapi$isExtended() {
        return HeightManager.isExtended(this.world);
    }

    /**
     * The downward scan for the precipitation surface stops at the bottom of the world instead of
     * {@code y = 0}, so rain, snow and lightning reach shafts below zero.
     */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = "getPrecipitationHeight", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$precipitationScanFloor(int original) {
        return ccapi$isExtended() ? ccapi$height().minY() : original;
    }

    /**
     * Vanilla marks "no surface found" with {@code -1}, a real height below zero; such worlds use
     * the bottom of the world instead. Both {@code -1} of the method are that marker.
     */
    @ModifyConstant(method = "getPrecipitationHeight", constant = @Constant(intValue = -1))
    private int ccapi$noPrecipitationSurface(int original) {
        if (!ccapi$isExtended()) {
            return original;
        }

        int minY = ccapi$height().minY();

        return minY < 0 ? minY : original;
    }
}
