package sayys.ccapi.api.generation;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

import sayys.ccapi.platform.registry.Registries;

/**
 * The blocks that count as base stone of the underground, like the modern {@code base_stone_overworld} tag. Carvers cut
 * through them as through stone.
 *
 * <p>Stone always counts. Register other stone, such as deepslate, during pre-initialization.</p>
 *
 * <pre>{@code
 * BaseStone.register(new ResourceLocation("examplemod", "marble"), state -> state.getBlock() == MARBLE);
 * }</pre>
 */
public final class BaseStone {
    private BaseStone() {}

    /**
     * A registered base stone.
     *
     * @param id the id, naming it in the registry dump and in messages
     * @param matcher accepts the states that count
     */
    public record Entry(ResourceLocation id, Predicate<IBlockState> matcher) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(matcher, "matcher");
        }

        /** Returns the mod that registered it: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Adds block states that count as base stone. Called on every carved block, so the matcher has to
     * be cheap.
     *
     * @param id the id, unique among registered base stones
     * @param matcher accepts the states to add
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, Predicate<IBlockState> matcher) {
        Registries.BASE_STONES.register(new Entry(id, matcher));
    }

    /** Returns the registered base stones, in the order of registration. */
    public static List<Entry> registered() {
        return Registries.BASE_STONES.registered();
    }

    /**
     * Tests whether a state counts as base stone.
     *
     * @return {@code true} for stone and registered states
     */
    public static boolean test(IBlockState state) {
        return Registries.BASE_STONES.test(state);
    }
}
