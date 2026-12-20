package sayys.ccapi.mixin.compat.otg;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pg85.otg.forge.world.ForgeWorld;
import com.pg85.otg.generator.ChunkBuffer;
import net.minecraft.world.World;
import net.minecraft.world.gen.MapGenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.platform.underground.FeatureToggles;
import sayys.ccapi.platform.underground.UndergroundManager;

/**
 * OTG runs its own caves only while Forge's event hands it vanilla's cave generator itself, and takes anything else for
 * another mod's caves. Caves &amp; Cliffs API wraps vanilla's generator for the caves toggle, which is no such
 * replacement: OTG keeps its own caves, and the caves toggle switches them off.
 */
@Mixin(value = ForgeWorld.class, remap = false)
public abstract class MixinForgeWorld {
    @Shadow(remap = false)
    private MapGenBase cavesGen;

    @Shadow(remap = false)
    public World world;

    @WrapMethod(method = "generateModdedCaveGen", remap = false)
    private boolean ccapi$ownCaves(int x, int z, ChunkBuffer chunkBuffer, Operation<Boolean> original) {
        if (FeatureToggles.isWrappedVanillaCaves(this.cavesGen)) {
            // true tells OTG that the caves are done, so it skips its own.
            return !UndergroundManager.get(this.world).isEnabled(VanillaFeature.CAVES);
        }

        return original.call(x, z, chunkBuffer);
    }
}
