package sayys.ccapi.platform.registry;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.Reference;
import sayys.ccapi.api.util.BlockSpec;

/**
 * The matching behind {@link sayys.ccapi.api.util.BlockSet}: a block name matches every state of the block, a
 * name with metadata the one state, an ore dictionary name every block whose item is in it.
 */
public final class BlockSetMatcher implements ValueSets.Resolvable {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private final String description;
    private final List<BlockSpec> blocks;
    private final List<String> oreNames;
    private final ToIntFunction<String> oreId;
    private final Function<IBlockState, int[]> oreIds;
    private volatile @Nullable Resolved resolved;

    /**
     * Creates the matcher of a set, reading the ore dictionary.
     *
     * @param description the set as printed, for messages
     * @param blocks the blocks
     * @param oreNames the ore dictionary names
     */
    public BlockSetMatcher(String description, List<BlockSpec> blocks, List<String> oreNames) {
        this(description, blocks, oreNames, BlockSetMatcher::oreIdOf, BlockSetMatcher::oreIdsOf);
    }

    /**
     * Creates the matcher of a set with a dictionary of its own, for tests.
     *
     * @param description the set as printed, for messages
     * @param blocks the blocks
     * @param oreNames the ore dictionary names
     * @param oreId the id of an ore name, or {@code -1} if there is none
     * @param oreIds the ore ids of a state's item
     */
    BlockSetMatcher(
        String description,
        List<BlockSpec> blocks,
        List<String> oreNames,
        ToIntFunction<String> oreId,
        Function<IBlockState, int[]> oreIds
    ) {
        this.description = description;
        this.blocks = List.copyOf(blocks);
        this.oreNames = List.copyOf(oreNames);
        this.oreId = oreId;
        this.oreIds = oreIds;
    }

    /**
     * Tests a state. Before the names are resolved, they are looked up on every call.
     *
     * @param state the state
     * @return {@code true} if the set matches it
     */
    public boolean test(IBlockState state) {
        Resolved current = this.resolved;

        return (current != null ? current : this.compute(false)).test(state);
    }

    @Override
    public void resolve() {
        if (this.resolved == null) {
            this.resolved = this.compute(true);
        }
    }

    private Resolved compute(boolean report) {
        Set<Block> anyState = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<IBlockState> states = Collections.newSetFromMap(new IdentityHashMap<>());

        for (BlockSpec spec : this.blocks) {
            ResourceLocation name = new ResourceLocation(spec.name());
            Block block = Block.REGISTRY.containsKey(name) ? Block.REGISTRY.getObject(name) : null;

            if (block == null) {
                if (report) {
                    LOGGER.warn("Block set {}: no block {}; it matches nothing", this.description, spec.name());
                }
            } else if (!spec.hasMeta()) {
                anyState.add(block);
            } else {
                IBlockState state = stateOf(block, spec.meta());

                if (state != null) {
                    states.add(state);
                } else if (report) {
                    LOGGER.warn(
                        "Block set {}: block {} has no metadata {}; it matches nothing",
                        this.description,
                        spec.name(),
                        spec.meta()
                    );
                }
            }
        }

        int[] ids = this.oreNames.stream().mapToInt(oreName -> {
            int id = this.oreId.applyAsInt(oreName);

            if (id < 0 && report) {
                LOGGER.warn("Block set {}: no ore dictionary name {}; it matches nothing", this.description, oreName);
            }

            return id;
        }).filter(id -> id >= 0).sorted().toArray();

        return new Resolved(anyState, states, ids, this.oreIds);
    }

    // 1.12.2 turns metadata into a state only through Block#getStateFromMeta, deprecated as 'call through IBlockState'.
    @SuppressWarnings("deprecation")
    private static @Nullable IBlockState stateOf(Block block, int meta) {
        try {
            IBlockState state = block.getStateFromMeta(meta);

            return block.getMetaFromState(state) == meta ? state : null;
        } catch (RuntimeException unsupported) {
            return null;
        }
    }

    private static int oreIdOf(String name) {
        return OreDictionary.doesOreNameExist(name) ? OreDictionary.getOreID(name) : -1;
    }

    private static int[] oreIdsOf(IBlockState state) {
        Block block = state.getBlock();
        Item item = Item.getItemFromBlock(block);

        return item == Items.AIR
            ? new int[0]
            : OreDictionary.getOreIDs(new ItemStack(item, 1, block.damageDropped(state)));
    }

    /**
     * The resolved names. Ore dictionary answers are kept per state, since a state's item never changes, in an identity
     * map that is copied for each new state: states are singletons whose {@code hashCode} is costly and often equal,
     * the map is read on every test during generation, and new states are rare.
     */
    private static final class Resolved {
        private final Set<Block> anyState;
        private final Set<IBlockState> states;
        private final int[] oreIds;
        private final Function<IBlockState, int[]> lookup;
        private volatile Map<IBlockState, Boolean> oreAnswers = new IdentityHashMap<>();

        Resolved(Set<Block> anyState, Set<IBlockState> states, int[] oreIds, Function<IBlockState, int[]> lookup) {
            this.anyState = anyState;
            this.states = states;
            this.oreIds = oreIds;
            this.lookup = lookup;
        }

        boolean test(IBlockState state) {
            if (this.anyState.contains(state.getBlock()) || this.states.contains(state)) {
                return true;
            }

            if (this.oreIds.length == 0) {
                return false;
            }

            Boolean known = this.oreAnswers.get(state);

            return known != null ? known : this.answer(state);
        }

        private synchronized boolean answer(IBlockState state) {
            Boolean known = this.oreAnswers.get(state);

            if (known != null) {
                return known;
            }

            boolean inDictionary = Arrays.stream(this.lookup.apply(state))
                .anyMatch(id -> Arrays.binarySearch(this.oreIds, id) >= 0);
            Map<IBlockState, Boolean> answers = new IdentityHashMap<>(this.oreAnswers);
            answers.put(state, inDictionary);
            this.oreAnswers = answers;

            return inDictionary;
        }
    }
}
