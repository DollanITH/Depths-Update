package sayys.ccapi.mixin.compat.otg;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.pg85.otg.generator.terrain.CavesGen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.core.DeepFill;
import sayys.ccapi.platform.compat.OtgCompat;

/**
 * OTG's caves in extended worlds: they start from the preset's range with its bottom moved down by the depth the world
 * gains ({@code CaveMinAltitude} 8 acts as {@code -56} at {@code minY = -64}), and carve down to the bedrock floor
 * at the bottom of the world instead of {@code y = 1}. At vanilla height nothing changes.
 */
@Mixin(value = CavesGen.class, remap = false)
public abstract class MixinCavesGen {
    @Definition(id = "caveMinAltitude", field = "Lcom/pg85/otg/configuration/world/WorldConfig;caveMinAltitude:I")
    @Expression("?.caveMinAltitude")
    @ModifyExpressionValue(method = "generateChunk", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false)
    private int ccapi$lowestStart(int original) {
        return original - OtgCompat.addedDepth(((IMixinTerrainGenBase) (Object) this).ccapi$getWorld());
    }

    /**
     * The bound a cave step carves above: {@code Math.max(1, ...)} in OTG Continued, an if in OTG before. OTG's caves
     * cut any solid block, bedrock too, so in extended worlds the bound is the top of the bedrock floor's layers.
     */
    @Definition(id = "max", method = "Ljava/lang/Math;max(II)I")
    @Definition(id = "maxDepth", local = @Local(type = int.class, index = 44))
    @Expression({"max(@(1), ?)", "maxDepth < @(1)", "maxDepth = @(1)"})
    @ModifyExpressionValue(method = "generateCaveNode", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false)
    private int ccapi$lowestCarvedY(int original) {
        int depth = OtgCompat.addedDepth(((IMixinTerrainGenBase) (Object) this).ccapi$getWorld());

        return depth == 0 ? original : DeepFill.BEDROCK_LAYERS - 1 - depth;
    }
}
