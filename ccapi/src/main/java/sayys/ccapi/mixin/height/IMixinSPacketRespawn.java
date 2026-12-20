package sayys.ccapi.mixin.height;

import net.minecraft.network.play.server.SPacketRespawn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the dimension of a respawn packet the server sends, so that the height of that dimension goes with it.
 */
@Mixin(SPacketRespawn.class)
public interface IMixinSPacketRespawn {
    @Accessor("dimensionID")
    int ccapi$getDimensionId();
}
