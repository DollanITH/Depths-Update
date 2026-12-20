package sayys.ccapi.api;

import net.minecraft.world.World;

import sayys.ccapi.Reference;
import sayys.ccapi.api.height.HeightInfo;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.underground.UndergroundSettings;
import sayys.ccapi.platform.height.HeightManager;
import sayys.ccapi.platform.policy.PolicyManager;
import sayys.ccapi.platform.underground.UndergroundManager;

/**
 * Entry point of Caves &amp; Cliffs API for consumer mods.
 */
public final class CCAPI {
    /** Mod id, for dependency strings such as {@code "required-after:" + CCAPI.MOD_ID}. */
    public static final String MOD_ID = Reference.MOD_ID;

    /** Version of this Caves &amp; Cliffs API build. */
    public static final String VERSION = Reference.VERSION;

    private CCAPI() {}

    /**
     * Returns height info for the given world: the layout locked for it on the server, the layout
     * the server sent on the client. Returns the vanilla blocks 0 to 255 for non-extended worlds.
     */
    public static HeightInfo getHeightInfo(World world) {
        return HeightManager.get(world);
    }

    /**
     * Returns the height of a dimension: of its loaded server world, otherwise as configured, which may differ from a
     * layout already locked in a world. Prefer {@link #getHeightInfo(World)}.
     */
    public static HeightInfo getHeightInfo(int dimensionId) {
        return HeightManager.get(dimensionId);
    }

    /**
     * Returns the underground settings of the given world: lava level, sea level, cave fluid and the
     * vanilla features switched off.
     */
    public static UndergroundSettings getUnderground(World world) {
        return UndergroundManager.get(world);
    }

    /**
     * Returns the underground settings of a dimension: of its loaded server world, otherwise as configured. Prefer
     * {@link #getUnderground(World)}.
     */
    public static UndergroundSettings getUnderground(int dimensionId) {
        return UndergroundManager.get(dimensionId);
    }

    /**
     * Returns the policy of the given world: the resolved value of every policy key, from the most specific of
     * its height range, dimension, world type and global layers.
     */
    public static UndergroundPolicy getPolicy(World world) {
        return PolicyManager.get(world);
    }

    /**
     * Returns the policy of a dimension: of its loaded server world, otherwise one resolved for the running server.
     * Prefer {@link #getPolicy(World)}.
     */
    public static UndergroundPolicy getPolicy(int dimensionId) {
        return PolicyManager.get(dimensionId);
    }

    /** Whether the given world has extended height (beyond vanilla 0-256). */
    public static boolean isHeightExtended(World world) {
        return HeightManager.isExtended(world);
    }

    /**
     * Whether the given dimension's loaded server world, or else its configuration, has extended
     * height. Prefer {@link #isHeightExtended(World)} where a world is at hand.
     */
    public static boolean isHeightExtended(int dimensionId) {
        return HeightManager.isExtended(dimensionId);
    }

    /**
     * Returns the lowest block Y of a world, as {@link #getHeightInfo(World)} gives it: {@code 0} at vanilla height.
     */
    public static int minY(World world) {
        return getHeightInfo(world).minY();
    }

    /**
     * Returns the first Y above a world, exclusive: {@code 256} at vanilla height, where code loops {@code y < 256}.
     */
    public static int topY(World world) {
        return getHeightInfo(world).topY();
    }
}
