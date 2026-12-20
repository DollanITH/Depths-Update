package sayys.ccapi.platform.registry;

/**
 * What every registry of Caves &amp; Cliffs API shares: it takes registrations until it closes, which happens before
 * the first server loads its worlds, so that no world generates part of its chunks without a registration.
 *
 * <p>A registry is an instance, so that a test can create one of its own; the game's are in {@link Registries}. The
 * public classes of the API keep only registering and reading, and forward to them.</p>
 */
public abstract class Registry {
    private final String closedMessage;
    private volatile boolean closed;

    /**
     * Creates an open registry.
     *
     * @param closedMessage the message of a registration refused after the registry closed
     */
    protected Registry(String closedMessage) {
        this.closedMessage = closedMessage;
    }

    /** Closes the registry: later registrations throw. */
    public final void close() {
        this.closed = true;
    }

    /**
     * Refuses a registration once the registry is closed.
     *
     * @throws IllegalStateException if the registry is closed
     */
    protected final void checkOpen() {
        if (this.closed) {
            throw new IllegalStateException(this.closedMessage);
        }
    }
}
