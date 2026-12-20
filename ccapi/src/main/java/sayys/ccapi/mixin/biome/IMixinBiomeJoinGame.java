package sayys.ccapi.mixin.biome;

import net.minecraft.network.play.server.SPacketJoinGame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the dimension of a join packet the server sends, so that the biome settings of that dimension go with it.
 */
@Mixin(SPacketJoinGame.class)
public interface IMixinBiomeJoinGame {
    @Accessor("dimension")
    int ccapi$getBiomeDimension();
}
