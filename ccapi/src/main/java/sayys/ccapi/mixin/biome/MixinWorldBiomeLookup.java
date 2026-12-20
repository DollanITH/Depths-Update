package sayys.ccapi.mixin.biome;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import sayys.ccapi.platform.biome.BiomeLookup;
import sayys.ccapi.platform.biome.WorldBiomes;

/**
 * Answers biome queries of unloaded positions in server worlds with 3D biomes from the biome source, as
 * vanilla answers them from the biome provider.
 */
@Mixin(World.class)
public abstract class MixinWorldBiomeLookup {
    @Shadow(remap = false)
    public abstract boolean isBlockLoaded(BlockPos pos);

    @WrapMethod(method = "getBiomeForCoordsBody", remap = false)
    private Biome ccapi$lookUpUnloaded3dBiome(BlockPos pos, Operation<Biome> original) {
        if ((Object) this instanceof WorldServer server && WorldBiomes.isEnabled(server) && !this.isBlockLoaded(pos)) {
            return BiomeLookup.getUnloadedBiome(server, pos);
        }

        return original.call(pos);
    }
}
