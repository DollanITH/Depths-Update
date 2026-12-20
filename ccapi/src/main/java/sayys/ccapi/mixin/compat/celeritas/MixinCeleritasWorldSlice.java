package sayys.ccapi.mixin.compat.celeritas;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.taumc.celeritas.impl.world.WorldSlice;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Celeritas reads the section being meshed as {@code storageArrays[sectionY]}; maps the section Y
 * to the storage index of the world being rendered. The section Y is the first {@code SectionPos#y()} that
 * {@code prepare} reads, as in Celeritas 2.4.0.
 */
@Mixin(value = WorldSlice.class, remap = false)
public class MixinCeleritasWorldSlice {
    @ModifyExpressionValue(
        method = "prepare",
        at = @At(value = "INVOKE", target = "Lorg/embeddedt/embeddium/impl/util/position/SectionPos;y()I", ordinal = 0)
    )
    private static int ccapi$remapSectionYForStorageAccess(int sectionY, @Local(argsOnly = true) World world) {
        return HeightManager.get(world).sectionToStorageIndex(sectionY);
    }
}
