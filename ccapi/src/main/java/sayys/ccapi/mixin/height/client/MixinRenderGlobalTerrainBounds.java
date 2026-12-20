package sayys.ccapi.mixin.height.client;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Extends the render chunk visibility search of {@link RenderGlobal} to the world height.
 *
 * <p>The first {@code 8} of {@code setupTerrain} is the bottom start, {@code cameraPos.getY() > 0 ? 248 : 8}; the
 * others offset render chunk centres. Read from the Cleanroom 1.12.2 bytecode: expressions have no conditional
 * operator to name it by.</p>
 *
 * <p>Not applied with OptiFine or Celeritas, which replace {@code setupTerrain} with their own search.</p>
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobalTerrainBounds {
    @Shadow
    private WorldClient world;

    /** Both {@code cameraPos.getY() > 0}: which end the search starts from when the camera is outside the world. */
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(0)")
    @ModifyExpressionValue(method = "setupTerrain", at = @At("MIXINEXTRAS:EXPRESSION"), require = 2, allow = 2)
    private int ccapi$cameraAboveY(int original) {
        return HeightManager.getMinY(this.world);
    }

    /** Start of the visibility search from above: the centre of the topmost render chunks. */
    @ModifyConstant(method = "setupTerrain", constant = @Constant(intValue = 248))
    private int ccapi$searchFromTop(int original) {
        return HeightManager.getTopY(this.world) - SectionPos.SECTION_HALF_SIZE;
    }

    /** Start of the visibility search from below: the centre of the lowest render chunks. */
    @ModifyConstant(method = "setupTerrain", constant = @Constant(intValue = 8, ordinal = 0))
    private int ccapi$searchFromBottom(int original) {
        return HeightManager.getMinY(this.world) + SectionPos.SECTION_HALF_SIZE;
    }
}
