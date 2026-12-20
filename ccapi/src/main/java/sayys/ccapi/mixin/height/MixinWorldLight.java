package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Light lookups of a world over its whole height: moves 1.12.2's bounds of {@code getLight} and {@code getLightFor}
 * ({@code 0}, {@code 256}, and the clamps to {@code 255} and {@code 0}) to the world's own, so positions below
 * {@code y = 0} and above {@code y = 255} read their own sections, which {@code MixinChunk} stores. Worlds of vanilla
 * height keep vanilla's bounds.
 *
 * <p>Its own toggle, {@code worldLight}, so that a conflict with a lighting mod can be resolved without switching off
 * extended heights; without it, light outside {@code 0..255} reads as vanilla reads it.</p>
 */
@Mixin(World.class)
public abstract class MixinWorldLight {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(
        method = "getLight(Lnet/minecraft/util/math/BlockPos;)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$lightMinY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(256)")
    @ModifyExpressionValue(
        method = "getLight(Lnet/minecraft/util/math/BlockPos;)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$lightTopY(int original) {
        return HeightManager.getTopY((World) (Object) this);
    }

    @Definition(id = "BlockPos", type = BlockPos.class)
    @Expression("new BlockPos(?, @(255), ?)")
    @ModifyExpressionValue(
        method = "getLight(Lnet/minecraft/util/math/BlockPos;)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$lightClampTop(int original) {
        return HeightManager.getTopY((World) (Object) this) - 1;
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(
        method = "getLight(Lnet/minecraft/util/math/BlockPos;Z)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$neighbourLightMinY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(256)")
    @ModifyExpressionValue(
        method = "getLight(Lnet/minecraft/util/math/BlockPos;Z)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$neighbourLightTopY(int original) {
        return HeightManager.getTopY((World) (Object) this);
    }

    @Definition(id = "BlockPos", type = BlockPos.class)
    @Expression("new BlockPos(?, @(255), ?)")
    @ModifyExpressionValue(
        method = "getLight(Lnet/minecraft/util/math/BlockPos;Z)I",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private int ccapi$neighbourLightClampTop(int original) {
        return HeightManager.getTopY((World) (Object) this) - 1;
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(0)")
    @ModifyExpressionValue(method = "getLightFor", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$lightForMinY(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    @Definition(id = "BlockPos", type = BlockPos.class)
    @Expression("new BlockPos(?, @(0), ?)")
    @ModifyExpressionValue(method = "getLightFor", at = @At("MIXINEXTRAS:EXPRESSION"), allow = 1)
    private int ccapi$lightForClampBottom(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }

    /**
     * The lowest heightmap value assumed for an unloaded chunk is the bottom of the world, not
     * {@code y = 0}, so skylight gap rechecks next to unloaded chunks reach below zero.
     */
    @ModifyConstant(method = "getChunksLowestHorizon", constant = @Constant(intValue = 0))
    private int ccapi$unloadedLowestHorizon(int original) {
        return HeightManager.getMinY((World) (Object) this);
    }
}
