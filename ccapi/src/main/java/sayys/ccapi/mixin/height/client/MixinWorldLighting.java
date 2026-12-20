package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * {@code getLightFromNeighborsFor}, the light the client draws a block with, raises positions below the world to its
 * bottom, {@code minY} instead of {@code y = 0}. The rest runs as vanilla's: {@code isValid} and the chunk's light
 * already cover the extended height.
 */
@Mixin(World.class)
public abstract class MixinWorldLighting {
    /** {@code pos.getY() < 0}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(method = "getLightFromNeighborsFor", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$neighborLightMinY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    /** The {@code 0} of {@code new BlockPos(pos.getX(), 0, pos.getZ())}. */
    @Definition(id = "BlockPos", type = BlockPos.class)
    @Expression("new BlockPos(?, @(0), ?)")
    @ModifyExpressionValue(method = "getLightFromNeighborsFor", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$neighborLightClampY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }
}
