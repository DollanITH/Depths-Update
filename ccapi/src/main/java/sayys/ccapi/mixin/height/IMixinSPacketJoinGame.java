package sayys.ccapi.mixin.height;

import net.minecraft.network.play.server.SPacketJoinGame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the dimension of a join packet the server sends, so that the height of that dimension goes with it.
 */
@Mixin(SPacketJoinGame.class)
public interface IMixinSPacketJoinGame {
    @Accessor("dimension")
    int ccapi$getDimension();
}
