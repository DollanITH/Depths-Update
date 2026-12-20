package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.placement.HostStones;

/** The host stones behind {@link HostStones}, asked in registration order. */
public final class HostStoneRegistry extends Registry {
    private final List<HostStones.Host> hosts = new ArrayList<>();
    private volatile List<HostStones.Host> registered = List.of();

    /** Creates an empty, open registry. */
    public HostStoneRegistry() {
        super("Host stones have to be registered before a server loads its worlds");
    }

    /**
     * Registers a host stone.
     *
     * @param host the host stone
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a host stone of the same id is registered
     */
    public synchronized void register(HostStones.Host host) {
        checkOpen();

        if (this.hosts.stream().anyMatch(existing -> existing.id().equals(host.id()))) {
            throw new IllegalArgumentException("Host stone " + host.id() + " is already registered");
        }

        this.hosts.add(host);
        this.registered = List.copyOf(this.hosts);
    }

    /**
     * Returns the host stones, in registration order.
     *
     * @return the host stones
     */
    public List<HostStones.Host> registered() {
        return this.registered;
    }

    /**
     * Returns the first host stone that matches a block.
     *
     * @param state the block
     * @return the host stone, or {@code null}
     */
    public HostStones.@Nullable Host find(IBlockState state) {
        for (HostStones.Host host : this.registered) {
            if (host.host().test(state)) {
                return host;
            }
        }

        return null;
    }
}
