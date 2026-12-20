package sayys.ccapi.mixin.compat.otg;

import com.pg85.otg.common.LocalWorld;
import com.pg85.otg.generator.terrain.TerrainGenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the world of OTG's carvers, so that the cave and ravine compat patches find the world's height and policy.
 */
@Mixin(value = TerrainGenBase.class, remap = false)
public interface IMixinTerrainGenBase {
    @Accessor(value = "world", remap = false)
    LocalWorld ccapi$getWorld();
}
