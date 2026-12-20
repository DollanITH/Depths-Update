package sayys.ccapi.mixin.height;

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
 * The height bounds of a chunk cache's block lookups, as pathfinding and rendering read them: the bottom and the top of
 * the world instead of {@code 0} and {@code 256}. Vanilla's code runs unchanged between them, through the chunks' own
 * storage; worlds of vanilla height keep vanilla's bounds.
 */
@Mixin(ChunkCache.class)
public abstract class MixinChunkCache {
    @Shadow
    protected World world;

    /** {@code pos.getY() >= 0} of {@code getBlockState}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(method = "getBlockState", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$blockMinY(int original) {
        return HeightManager.getMinY(this.world);
    }

    /** {@code pos.getY() < 256} of {@code getBlockState}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(256)")
    @ModifyExpressionValue(method = "getBlockState", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$blockTopY(int original) {
        return HeightManager.getTopY(this.world);
    }

    /** {@code pos.getY() < 0} of Forge's {@code isSideSolid}, which answers its default outside the world. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(method = "isSideSolid", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false, allow = 1)
    private int ccapi$sideMinY(int original) {
        return HeightManager.getMinY(this.world);
    }

    /** {@code pos.getY() >= 256} of Forge's {@code isSideSolid}. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(256)")
    @ModifyExpressionValue(method = "isSideSolid", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false, allow = 1)
    private int ccapi$sideTopY(int original) {
        return HeightManager.getTopY(this.world);
    }
}
