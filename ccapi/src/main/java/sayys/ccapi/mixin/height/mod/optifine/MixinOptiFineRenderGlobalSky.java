package sayys.ccapi.mixin.height.mod.optifine;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.client.SkyBox;

/**
 * OptiFine variant of {@code MixinRenderGlobalSky}, applied only with OptiFine.
 *
 * <p>OptiFine rewrites {@code renderSky}. Where its version keeps the vanilla box constant, the box
 * is adjusted the same way; where it does not, this Mixin applies nowhere instead of failing, and
 * the box keeps its vanilla height.</p>
 */
@Mixin(RenderGlobal.class)
public abstract class MixinOptiFineRenderGlobalSky {
    @Shadow
    private WorldClient world;

    @ModifyConstant(method = "renderSky(FI)V", constant = @Constant(doubleValue = 65.0), require = 0)
    private double ccapi$skyBoxFromWorldBottom(double original) {
        return SkyBox.heightConstant(original, this.world);
    }
}
