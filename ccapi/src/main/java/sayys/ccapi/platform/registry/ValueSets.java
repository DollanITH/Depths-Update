package sayys.ccapi.platform.registry;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolves the names in value sets (block sets, biome sets) once every block, biome and dictionary entry exists:
 * when the registries close, before the first server loads its worlds. A set made later resolves at once.
 */
public final class ValueSets {
    /** A set whose names are resolved once. */
    public interface Resolvable {
        /** Resolves the names, reporting those that name nothing. Called once. */
        void resolve();
    }

    private final List<Resolvable> pending = new ArrayList<>();
    private boolean resolved;

    /**
     * Resolves a set when the registries close, or at once if they have.
     *
     * @param set the set
     */
    public synchronized void track(Resolvable set) {
        if (this.resolved) {
            set.resolve();
        } else {
            this.pending.add(set);
        }
    }

    /** Resolves every set made so far; later sets resolve when they are made. */
    public synchronized void resolveAll() {
        this.resolved = true;
        this.pending.forEach(Resolvable::resolve);
        this.pending.clear();
    }
}
