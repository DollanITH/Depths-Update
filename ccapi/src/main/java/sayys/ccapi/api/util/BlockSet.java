package sayys.ccapi.api.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.block.state.IBlockState;

import sayys.ccapi.platform.registry.BlockSetMatcher;
import sayys.ccapi.platform.registry.Registries;

/**
 * A set of blocks given by name, name with metadata, or ore dictionary name. It goes wherever the API takes a
 * {@code Predicate<IBlockState>}.
 *
 * <p>{@code minecraft:stone} matches every state of the block, {@code minecraft:stone:1} only that one
 * ({@link BlockSpec} syntax). Names are looked up when the registries close, before the first server loads its worlds;
 * one that resolves to nothing is logged and matches nothing. Unlike a lambda, a set can be printed, compared and
 * written to a file.</p>
 *
 * <pre>{@code
 * BaseStone.register(new ResourceLocation("examplemod", "slate"),
 *     BlockSet.of("examplemod:slate").withOreNames("stoneSlate"));
 * }</pre>
 */
public final class BlockSet implements Predicate<IBlockState> {
    private final List<BlockSpec> blocks;
    private final List<String> oreNames;
    private final BlockSetMatcher matcher;

    private BlockSet(List<BlockSpec> blocks, List<String> oreNames) {
        if (blocks.isEmpty() && oreNames.isEmpty()) {
            throw new IllegalArgumentException("Name at least one block or ore dictionary name");
        }

        for (BlockSpec block : blocks) {
            if (block.name().isBlank()) {
                throw new IllegalArgumentException("A block name is empty");
            }
        }

        for (String oreName : oreNames) {
            if (oreName.isBlank()) {
                throw new IllegalArgumentException("An ore dictionary name is empty");
            }
        }

        this.blocks = List.copyOf(blocks);
        this.oreNames = List.copyOf(oreNames);
        this.matcher = new BlockSetMatcher(this.toString(), this.blocks, this.oreNames);
        Registries.VALUE_SETS.track(this.matcher);
    }

    /**
     * Returns a set of blocks by name, in {@link BlockSpec} syntax: {@code modid:name} for every state,
     * {@code modid:name:meta} or {@code modid:name@meta} for one.
     *
     * @param blocks the block names
     * @throws IllegalArgumentException if no name is given or one is empty
     */
    public static BlockSet of(String... blocks) {
        return new BlockSet(Arrays.stream(blocks).map(BlockSpec::parse).toList(), List.of());
    }

    /**
     * Returns a set of blocks by reference.
     *
     * @param blocks the block references
     * @throws IllegalArgumentException if no reference is given or a name is empty
     */
    public static BlockSet of(BlockSpec... blocks) {
        return new BlockSet(List.of(blocks), List.of());
    }

    /**
     * Returns a set of the blocks in the ore dictionary under some names, such as {@code stoneDeepslate}.
     *
     * @param oreNames the ore dictionary names
     * @throws IllegalArgumentException if no name is given or one is empty
     */
    public static BlockSet ofOreNames(String... oreNames) {
        return new BlockSet(List.of(), List.of(oreNames));
    }

    /**
     * Returns this set with the blocks under more ore dictionary names.
     *
     * @param oreNames the ore dictionary names
     * @throws IllegalArgumentException if a name is empty
     */
    public BlockSet withOreNames(String... oreNames) {
        List<String> names = new ArrayList<>(this.oreNames);
        names.addAll(List.of(oreNames));

        return new BlockSet(this.blocks, names);
    }

    /**
     * Returns the blocks named, in order.
     *
     * @return the block references
     */
    public List<BlockSpec> blocks() {
        return this.blocks;
    }

    /** Returns the ore dictionary names, in order. */
    public List<String> oreNames() {
        return this.oreNames;
    }

    /** Tests whether the set matches a block state. */
    @Override
    public boolean test(IBlockState state) {
        return this.matcher.test(state);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof BlockSet set && set.blocks.equals(this.blocks) && set.oreNames.equals(this.oreNames);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.blocks, this.oreNames);
    }

    /**
     * Prints the set, such as {@code minecraft:stone, minecraft:dirt:1, #stoneDeepslate}, with ore dictionary names
     * after a {@code #}.
     *
     * @return the printed set
     */
    @Override
    public String toString() {
        return Stream.concat(
            this.blocks.stream().map(block -> block.hasMeta() ? block.name() + ":" + block.meta() : block.name()),
            this.oreNames.stream().map(name -> "#" + name)
        ).collect(Collectors.joining(", "));
    }
}
