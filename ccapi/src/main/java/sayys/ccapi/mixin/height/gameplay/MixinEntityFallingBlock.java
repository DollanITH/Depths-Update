package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.item.EntityFallingBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.world.FallingBlockDamage;

/**
 * A falling block that falls for too long drops as an item only outside the world height, not
 * anywhere below {@code y = 1}. Its damage can be set per block, as modern vanilla's falling stalactites need.
 */
@Mixin(EntityFallingBlock.class)
public abstract class MixinEntityFallingBlock implements FallingBlockDamage {
    @Shadow
    private float fallHurtAmount;

    @Shadow
    private int fallHurtMax;

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(1)")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$dropBelowY(int original) {
        return HeightManager.getMinY(((EntityFallingBlock) (Object) this).world) + original;
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(256)")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$dropAboveY(int original) {
        return HeightManager.getTopY(((EntityFallingBlock) (Object) this).world);
    }

    @Override
    public void ccapi$setFallDamage(float perBlock, int max) {
        this.fallHurtAmount = perBlock;
        this.fallHurtMax = max;
    }
}
