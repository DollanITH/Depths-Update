package sayys.ccapi.mixin.height;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.core.HeightContext;
import sayys.ccapi.core.Layouts;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Reports the height of extended worlds through the 1.12.2 provider methods, which mean exclusive
 * top Y coordinates: {@code getHeight()} the top of the world, {@code getActualHeight()} the top of
 * the logical height that portals and random teleports stay below.
 *
 * <p>Worlds still under construction and unextended worlds see the provider's own values.
 * Providers overriding these methods without calling {@code super} are not affected.</p>
 */
@Mixin(WorldProvider.class)
public abstract class MixinWorldProvider {
    @Shadow
    protected World world;

    @ModifyReturnValue(method = "getHeight", at = @At("RETURN"), remap = false)
    private int ccapi$topY(int original) {
        return HeightManager.isExtended(this.world) ? HeightManager.get(this.world).topY() : original;
    }

    @ModifyReturnValue(method = "getActualHeight", at = @At("RETURN"), remap = false)
    private int ccapi$logicalTopY(int original) {
        if (!HeightManager.isExtended(this.world)) {
            return original;
        }

        HeightContext heightContext = HeightManager.get(this.world);

        return Layouts.logicalTopY(heightContext.layout());
    }
}
