package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

import sayys.ccapi.api.generation.BaseStone;

/** The base stones behind {@link BaseStone}, with stone always among them. */
public final class BaseStoneRegistry extends Registry {
    private final List<BaseStone.Entry> entries = new ArrayList<>();
    private volatile List<BaseStone.Entry> registered = List.of();
    @SuppressWarnings("unchecked")
    private volatile Predicate<IBlockState>[] matchers = new Predicate[0];

    /** Creates an empty, open registry. */
    public BaseStoneRegistry() {
        super("Base stones have to be registered before a server loads its worlds");
    }

    /**
     * Registers a base stone.
     *
     * @param entry the base stone
     * @throws IllegalStateException if the registry is closed
     * @throws IllegalArgumentException if a base stone of the same id is registered
     */
    @SuppressWarnings("unchecked")
    public synchronized void register(BaseStone.Entry entry) {
        checkOpen();

        if (this.entries.stream().anyMatch(existing -> existing.id().equals(entry.id()))) {
            throw new IllegalArgumentException("Base stone " + entry.id() + " is already registered");
        }

        this.entries.add(entry);
        this.registered = List.copyOf(this.entries);
        this.matchers = this.entries.stream().map(BaseStone.Entry::matcher).toArray(Predicate[]::new);
    }

    /**
     * Returns the base stones, in registration order.
     *
     * @return the base stones
     */
    public List<BaseStone.Entry> registered() {
        return this.registered;
    }

    /**
     * Tests whether a state counts as base stone; asked for every carved block.
     *
     * @param state the state
     * @return {@code true} for stone and registered states
     */
    public boolean test(IBlockState state) {
        if (state.getBlock() == Blocks.STONE) {
            return true;
        }

        for (Predicate<IBlockState> matcher : this.matchers) {
            if (matcher.test(state)) {
                return true;
            }
        }

        return false;
    }
}
