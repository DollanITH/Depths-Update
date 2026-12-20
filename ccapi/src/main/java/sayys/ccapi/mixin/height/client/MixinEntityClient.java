package sayys.ccapi.mixin.height.client;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The client-only spawn displacement of {@code Entity#preparePlayerToSpawn} covers the whole world height.
 */
@Mixin(Entity.class)
public abstract class MixinEntityClient {
    @Shadow
    public World world;

    /**
     * {@code posY > 0.0}, the first {@code 0.0} of the method; the later ones reset motion.
     */
    @ModifyConstant(method = "preparePlayerToSpawn", constant = @Constant(doubleValue = 0.0, ordinal = 0))
    private double ccapi$spawnMinY(double original) {
        return HeightManager.getMinY(this.world);
    }

    @ModifyConstant(method = "preparePlayerToSpawn", constant = @Constant(doubleValue = 256.0))
    private double ccapi$spawnTopY(double original) {
        return HeightManager.getTopY(this.world);
    }
}
