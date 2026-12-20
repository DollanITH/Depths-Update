package sayys.ccapi.core;

/**
 * Height state attached to every {@code World} by a Mixin.
 *
 * <p>Server worlds receive their resolved and locked context when they are constructed, client
 * worlds the context the server sent. Until then, and in worlds whose Mixin is disabled, the vanilla
 * context applies.</p>
 */
public interface HeightContextHolder {
    /** The context of this world. */
    HeightContext ccapi$heightContext();

    /** Whether this world uses a layout other than the vanilla layout of its dimension. */
    boolean ccapi$isHeightExtended();

    /**
     * Attaches a context.
     *
     * @param context the context
     * @param extended whether it differs from the dimension's vanilla layout
     */
    void ccapi$setHeightContext(HeightContext context, boolean extended);
}
