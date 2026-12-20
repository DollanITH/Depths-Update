package sayys.ccapi.platform.registry;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.util.BlockSpec;

/**
 * The ore variants of a host stone given by name, behind
 * {@link sayys.ccapi.api.placement.HostStones#register(ResourceLocation, sayys.ccapi.api.util.BlockSet, Map)}:
 * an ore named without metadata stands for every state of its block, with metadata for that state; a variant named
 * without metadata is its block's default state. An ore without an entry, or whose variant names no block, stays as
 * it is.
 */
public final class OreVariantMap implements Function<IBlockState, IBlockState>, ValueSets.Resolvable {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final ResourceLocation host;
    private final Map<BlockSpec, BlockSpec> variants;
    private volatile @Nullable Resolved resolved;

    /**
     * Creates the map of a host stone.
     *
     * @param host the host stone's id, for messages
     * @param variants the variant of each ore, by name in {@link BlockSpec} syntax, in order
     * @throws IllegalArgumentException if the map is empty or a name is empty
     */
    public OreVariantMap(ResourceLocation host, Map<String, String> variants) {
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("Give at least one ore and its variant");
        }

        Map<BlockSpec, BlockSpec> parsed = new LinkedHashMap<>();
        variants.forEach((ore, variant) -> parsed.put(parse(ore), parse(variant)));
        this.host = host;
        this.variants = parsed;
    }

    private static BlockSpec parse(String name) {
        BlockSpec spec = BlockSpec.parse(name);

        if (spec.name().isBlank()) {
            throw new IllegalArgumentException("A block name is empty");
        }

        return spec;
    }

    /**
     * Returns the variant of an ore. Before the names are resolved, they are looked up on every call.
     *
     * @param ore the ore placed in stone
     * @return the ore to place inside the host, the ore itself without a variant
     */
    @Override
    public IBlockState apply(IBlockState ore) {
        Resolved current = this.resolved;

        return (current != null ? current : this.compute(false)).apply(ore);
    }

    @Override
    public void resolve() {
        if (this.resolved == null) {
            this.resolved = this.compute(true);
        }
    }

    /**
     * Returns the map as names, in order.
     *
     * @return the variant of each ore
     */
    public Map<BlockSpec, BlockSpec> variants() {
        return Collections.unmodifiableMap(this.variants);
    }

    /**
     * Prints the map, such as {@code minecraft:coal_ore -> examplemod:deepslate_coal_ore}.
     *
     * @return the printed map
     */
    @Override
    public String toString() {
        return this.variants.entrySet()
            .stream()
            .map(entry -> print(entry.getKey()) + " -> " + print(entry.getValue()))
            .collect(Collectors.joining(", "));
    }

    private static String print(BlockSpec spec) {
        return spec.hasMeta() ? spec.name() + ":" + spec.meta() : spec.name();
    }

    private Resolved compute(boolean report) {
        Map<Block, IBlockState> byBlock = new IdentityHashMap<>();
        Map<IBlockState, IBlockState> byState = new IdentityHashMap<>();

        this.variants.forEach((oreName, variantName) -> {
            Block ore = block(oreName);
            Block variantBlock = block(variantName);
            IBlockState variant = variantBlock == null ? null : state(variantBlock, variantName);

            if (ore == null) {
                if (report) {
                    LOGGER.warn("Host stone {}: no ore block {}; its entry is not used", this.host, oreName.name());
                }
            } else if (variant == null) {
                if (report) {
                    LOGGER.warn(
                        "Host stone {}: no variant {} for {}; that ore stays as it is",
                        this.host,
                        print(variantName),
                        print(oreName)
                    );
                }
            } else if (oreName.hasMeta()) {
                IBlockState oreState = state(ore, oreName);

                if (oreState != null) {
                    byState.putIfAbsent(oreState, variant);
                } else if (report) {
                    LOGGER.warn(
                        "Host stone {}: block {} has no metadata {}; its entry is not used",
                        this.host,
                        oreName.name(),
                        oreName.meta()
                    );
                }
            } else {
                byBlock.putIfAbsent(ore, variant);
            }
        });

        return new Resolved(byBlock, byState);
    }

    private static @Nullable Block block(BlockSpec spec) {
        ResourceLocation name = new ResourceLocation(spec.name());

        return Block.REGISTRY.containsKey(name) ? Block.REGISTRY.getObject(name) : null;
    }

    // 1.12.2 turns metadata into a state only through Block#getStateFromMeta, deprecated as 'call through IBlockState'.
    @SuppressWarnings("deprecation")
    private static @Nullable IBlockState state(Block block, BlockSpec spec) {
        if (!spec.hasMeta()) {
            return block.getDefaultState();
        }

        try {
            IBlockState state = block.getStateFromMeta(spec.meta());

            return block.getMetaFromState(state) == spec.meta() ? state : null;
        } catch (RuntimeException unsupported) {
            return null;
        }
    }

    private record Resolved(Map<Block, IBlockState> byBlock, Map<IBlockState, IBlockState> byState) {
        IBlockState apply(IBlockState ore) {
            IBlockState variant = this.byState.get(ore);

            if (variant == null) {
                variant = this.byBlock.get(ore.getBlock());
            }

            return variant != null ? variant : ore;
        }
    }
}
