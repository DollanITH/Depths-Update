package sayys.ccapi.mixin.biome;

import net.minecraft.network.play.server.SPacketRespawn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the dimension of a respawn packet the server sends, so that the biome settings of that dimension go with it.
 */
@Mixin(SPacketRespawn.class)
public interface IMixinBiomeRespawn {
    @Accessor("dimensionID")
    int ccapi$getBiomeDimension();
}
