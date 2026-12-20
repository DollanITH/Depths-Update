package sayys.ccapi.mixin.height.client;

import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Extends the entity rendering of {@link RenderGlobal} to the world height: {@code renderEntities} holds one
 * {@code 0.0} and one {@code 256.0}, the entity bounds.
 *
 * <p>Not applied with OptiFine, which rewrites {@code RenderGlobal}.</p>
 */
@Mixin(RenderGlobal.class)
public abstract class MixinRenderGlobalBounds {
    @Shadow
    private WorldClient world;

    @ModifyConstant(method = "renderEntities", constant = @Constant(doubleValue = 0.0))
    private double ccapi$entityMinY(double original) {
        return HeightManager.getMinY(this.world);
    }

    @ModifyConstant(method = "renderEntities", constant = @Constant(doubleValue = 256.0))
    private double ccapi$entityTopY(double original) {
        return HeightManager.getTopY(this.world);
    }
}
