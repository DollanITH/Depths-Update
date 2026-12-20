package sayys.ccapi.mixin.height.client;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.client.SkyBox;

/**
 * Keeps the dark box below the horizon from covering the sky below {@code y = 0}, see {@link SkyBox}.
 *
 * <p>Not applied with OptiFine, which rewrites the sky rendering; see
 * {@code MixinOptiFineRenderGlobalSky}.</p>
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobalSky {
    @Shadow
    private WorldClient world;

    @ModifyConstant(method = "renderSky(FI)V", constant = @Constant(doubleValue = 65.0))
    private double ccapi$skyBoxFromWorldBottom(double original) {
        return SkyBox.heightConstant(original, this.world);
    }
}
