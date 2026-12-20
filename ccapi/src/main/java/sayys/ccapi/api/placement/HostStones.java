package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.util.BlockSet;
import sayys.ccapi.platform.registry.OreVariantMap;
import sayys.ccapi.platform.registry.Registries;

/**
 * Stone-like blocks that hold ores in a form of their own, such as deepslate holding deepslate ores.
 *
 * <p>Register host stones during mod loading, at the latest in post-initialization; the registry closes before
 * the first server loads its worlds. Registered hosts are used in two places:</p>
 * <ul>
 *   <li>{@link sayys.ccapi.api.feature.OreFeature#hosted} adds a target for every host.</li>
 *   <li>1.12.2 ore veins ({@code WorldGenMinable}) of vanilla and other mods that replace stone also replace
 *       host stones, and place the host's variant of their ore there. Needs the {@code placement} module.</li>
 * </ul>
 *
 * <p>A host is given as plain values, a {@link BlockSet} and a map of ore names, or as code, a test and a
 * function, for what names cannot say:</p>
 *
 * <pre>{@code
 * HostStones.register(new ResourceLocation("examplemod", "deepslate"), BlockSet.of("examplemod:deepslate"), Map.of(
 *     "minecraft:coal_ore", "examplemod:deepslate_coal_ore",
 *     "minecraft:iron_ore", "examplemod:deepslate_iron_ore"));
 *
 * HostStones.register(new ResourceLocation("examplemod", "deepslate"), state -> state.getBlock() == deepslate,
 *     ore -> DEEPSLATE_ORES.getOrDefault(ore, ore));
 * }</pre>
 */
public final class HostStones {
    private HostStones() {}

    /**
     * A registered host stone.
     *
     * @param id the id, naming it in the registry dump and in messages
     * @param host matches the host stone
     * @param variant returns the ore to place inside the host for an ore of stone, or {@code null} for no ore
     */
    public record Host(
        ResourceLocation id,
        Predicate<IBlockState> host,
        Function<IBlockState, @Nullable IBlockState> variant
    ) {
        public Host {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(host, "host");
            Objects.requireNonNull(variant, "variant");
        }

        /** Returns the mod that registered it: its id's namespace. */
        public String owner() {
            return this.id.getNamespace();
        }
    }

    /**
     * Registers a host stone. Hosts registered first are tested first. A host stone has no switch: turning it off
     * would leave its ores as stone ores inside it.
     *
     * @param id the id, unique among registered host stones
     * @param host matches the host stone
     * @param variant returns the ore to place inside the host for an ore of stone, or {@code null} for no ore;
     *     return the ore itself to place it unchanged
     * @throws IllegalArgumentException if the id is already registered
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(
        ResourceLocation id,
        Predicate<IBlockState> host,
        Function<IBlockState, @Nullable IBlockState> variant
    ) {
        Registries.HOST_STONES.register(new Host(id, host, variant));
    }

    /**
     * Registers a host stone and its variant of each ore, by name in {@link sayys.ccapi.api.util.BlockSpec} syntax. An
     * ore named without metadata stands for every state of its block; a variant named without metadata is its block's
     * default state. An ore without an entry is placed in the host as it is. Names that resolve to no block are logged
     * when the registries close.
     *
     * @param id the id, unique among registered host stones
     * @param host the blocks of the host stone
     * @param variants the variant of each ore, by name, in order
     * @throws IllegalArgumentException if the id is already registered, the map is empty or a name is empty
     * @throws IllegalStateException if a server has already started loading
     */
    public static void register(ResourceLocation id, BlockSet host, Map<String, String> variants) {
        OreVariantMap map = new OreVariantMap(id, variants);
        Registries.HOST_STONES.register(new Host(id, host, map));
        Registries.VALUE_SETS.track(map);
    }

    /** Returns the registered host stones, in the order of registration. */
    public static List<Host> registered() {
        return Registries.HOST_STONES.registered();
    }

    /**
     * Returns the first registered host matching a block.
     *
     * @param state the block
     * @return the host, or {@code null} if the block is no host stone
     */
    public static @Nullable Host find(IBlockState state) {
        return Registries.HOST_STONES.find(state);
    }
}
