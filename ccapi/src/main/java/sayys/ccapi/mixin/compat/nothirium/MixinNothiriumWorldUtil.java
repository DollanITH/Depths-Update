package sayys.ccapi.mixin.compat.nothirium;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import meldexun.nothirium.mc.util.WorldUtil;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Nothirium reads the section a render chunk meshes as {@code chunk.getBlockStorageArray()[sectionY]} for sections
 * {@code 0..15}. In extended worlds the bounds become the world's sections and the index the section's storage index,
 * in the world passed in. Worlds of vanilla height keep Nothirium's bounds and index.
 */
@Mixin(value = WorldUtil.class, remap = false)
public abstract class MixinNothiriumWorldUtil {
    /** {@code sectionY < 0} of {@code getSection(World, int, int, int)}. */
    @Expression("? < @(0)")
    @ModifyExpressionValue(
        method = "getSection(Lnet/minecraft/world/World;III)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private static int ccapi$minSection(int original, @Local(argsOnly = true) World world) {
        return HeightManager.get(world).minSection();
    }

    /** {@code sectionY >= 16}. */
    @Expression("? >= @(16)")
    @ModifyExpressionValue(
        method = "getSection(Lnet/minecraft/world/World;III)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private static int ccapi$aboveMaxSection(int original, @Local(argsOnly = true) World world) {
        return HeightManager.get(world).maxSection() + 1;
    }

    /** The index into the section array: the section's storage index. */
    @Expression("?[@(?)]")
    @ModifyExpressionValue(
        method = "getSection(Lnet/minecraft/world/World;III)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
        at = @At("MIXINEXTRAS:EXPRESSION"),
        allow = 1
    )
    private static int ccapi$storageIndex(int sectionY, @Local(argsOnly = true) World world) {
        return HeightManager.get(world).sectionToStorageIndex(sectionY);
    }
}
