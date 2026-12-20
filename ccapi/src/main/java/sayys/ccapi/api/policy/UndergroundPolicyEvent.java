package sayys.ccapi.api.policy;

import java.util.Objects;

import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.Event;

/**
 * Fired on {@code MinecraftForge.EVENT_BUS} once for every server world, when its policy is resolved. Values set here
 * override every layer and configuration file, for this world only.
 *
 * <p>The {@code height} keys have no effect here, because they are resolved before a world exists; register heights
 * with {@link Policies} or {@code HeightLayouts}.</p>
 */
public class UndergroundPolicyEvent extends Event {
    private final World world;
    private final PolicyValues overrides;

    /**
     * Creates the event.
     *
     * @param world the world being resolved
     * @param overrides receives the values set by listeners
     */
    public UndergroundPolicyEvent(World world, PolicyValues overrides) {
        this.world = Objects.requireNonNull(world, "world");
        this.overrides = Objects.requireNonNull(overrides, "overrides");
    }

    /** Returns the world whose policy is resolved. */
    public World getWorld() {
        return this.world;
    }

    /**
     * Sets the value of a key for the whole height.
     *
     * @param <T> the value type
     */
    public <T> void set(PolicyKey<T> key, T value) {
        this.overrides.set(key, value);
    }

    /**
     * Sets the value of a ranged key for a height range.
     *
     * @param key the ranged key
     * @param fromY the lowest Y, inclusive
     * @param toY the highest Y, inclusive
     * @param <T> the value type
     */
    public <T> void set(PolicyKey<T> key, int fromY, int toY, T value) {
        this.overrides.setRange(key, fromY, toY, value);
    }
}
