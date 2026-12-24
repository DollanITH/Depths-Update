package sayys.ccapi.mixin.compat.futuremc;

import java.util.Random;

import thedarkcolour.futuremc.world.gen.feature.FlowerWorldGen;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.world.World;

import sayys.ccapi.platform.height.HeightManager;

/** Adapts FutureMC's flower placement range to the world's vertical bounds. */
@Mixin(FlowerWorldGen.class)
public abstract class MixinFutureMCFlowerWorldGen {
    @Redirect(
        method = "generate(Ljava/util/Random;IILnet/minecraft/world/World;Lnet/minecraft/world/gen/IChunkGenerator;Lnet/minecraft/world/chunk/IChunkProvider;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Random;nextInt(I)I",
            ordinal = 2
        )
    )
    private int depthsupdate$flowerRandomBound(Random random, int original, @Local(argsOnly = true) World world) {
        var height = HeightManager.get(world);
        int bound = Math.max(original - height.minY(), 1);

        return height.minY() + random.nextInt(bound);
    }

    /** FutureMC caps flowers at Y=254 in skylight worlds; extend that cap with the world's top. */
    @ModifyConstant(
        method = "generate(Lnet/minecraft/world/World;Ljava/util/Random;Lnet/minecraft/util/math/BlockPos;)V",
        constant = @Constant(intValue = 255),
        require = 1,
        allow = 1
    )
    private int depthsupdate$flowerTop(int original, @Local(argsOnly = true) World world) {
        return HeightManager.get(world).topY() - 1;
    }
}
