package sayys.ccapi.platform.compat;

import com.pg85.otg.common.LocalWorld;
import com.pg85.otg.forge.world.ForgeWorld;

/** OTG, when installed: the depth of the world its carvers generate in. Used by the OTG Mixins only. */
public final class OtgCompat {
    private OtgCompat() {}

    /**
     * Returns how far one of OTG's worlds reaches below {@code y = 0}.
     *
     * @param world the world, as OTG's carvers hold it
     * @return the depth below {@code y = 0}, {@code 0} at vanilla height
     */
    public static int addedDepth(LocalWorld world) {
        return world instanceof ForgeWorld forgeWorld ? CarverStarts.addedDepth(forgeWorld.getWorld()) : 0;
    }
}
