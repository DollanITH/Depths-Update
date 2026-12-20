package sayys.ccapi.mixin.compat.otg;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.pg85.otg.generator.terrain.RavinesGen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import sayys.ccapi.platform.compat.OtgCompat;

/**
 * OTG's ravines in extended worlds: they start from the preset's range with its bottom moved down by the depth the
 * world gains, and carve down to the bottom of the world instead of {@code y = 1}. At vanilla height nothing changes.
 */
@Mixin(value = RavinesGen.class, remap = false)
public abstract class MixinRavinesGen {
    @Definition(id = "ravineMinAltitude", field = "Lcom/pg85/otg/configuration/world/WorldConfig;ravineMinAltitude:I")
    @Expression("?.ravineMinAltitude")
    @ModifyExpressionValue(method = "generateChunk", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false)
    private int ccapi$lowestStart(int original) {
        return original - OtgCompat.addedDepth(((IMixinTerrainGenBase) (Object) this).ccapi$getWorld());
    }

    /** The lowest Y a ravine step carves to. */
    @Definition(id = "maxDepth", local = @Local(type = int.class, index = 44))
    @Expression({"maxDepth < @(1)", "maxDepth = @(1)"})
    @ModifyExpressionValue(method = "placeBlocks", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false)
    private int ccapi$lowestCarvedY(int original) {
        return original - OtgCompat.addedDepth(((IMixinTerrainGenBase) (Object) this).ccapi$getWorld());
    }

    /**
     * A biome's replaced blocks are indexed by Y from {@code 0} to {@code 255}; below {@code y = 0} the surface block a
     * ravine looks for is the one of {@code y = 0}.
     */
    @ModifyArg(
        method = "placeBlocks",
        at = @At(
            value = "INVOKE",
            target = "Lcom/pg85/otg/configuration/biome/BiomeConfig;getSurfaceBlockReplaced(Lcom/pg85/otg/common/LocalWorld;I)Lcom/pg85/otg/common/LocalMaterialData;"
        ),
        index = 1,
        remap = false
    )
    private int ccapi$replacedBlocksY(int y) {
        return Math.max(0, y);
    }

    /**
     * The width of a ravine per height comes from an array indexed by Y from {@code 0}; below {@code y = 0} it mirrors
     * the heights above.
     */
    @Definition(id = "a", field = "Lcom/pg85/otg/generator/terrain/RavinesGen;a:[F")
    @Expression("this.a[@(?)]")
    @ModifyExpressionValue(method = "placeBlocks", at = @At("MIXINEXTRAS:EXPRESSION"), remap = false)
    private int ccapi$widthIndex(int original) {
        return Math.abs(original);
    }
}
