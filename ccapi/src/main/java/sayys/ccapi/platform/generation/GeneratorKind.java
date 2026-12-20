package sayys.ccapi.platform.generation;

import net.minecraft.world.gen.ChunkGeneratorDebug;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.ChunkGeneratorHell;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;
import org.jspecify.annotations.Nullable;

/**
 * What a chunk generator is to the generation steps. The one place that asks vanilla's generator classes what they
 * are.
 */
public enum GeneratorKind {
    /**
     * Exactly vanilla's Overworld generator, which Caves &amp; Cliffs API completes from inside. A subclass is
     * {@link #OTHER}: it may have replaced the methods the completion hooks into.
     */
    VANILLA_OVERWORLD,
    /** Exactly vanilla's Nether generator, whose bedrock floor and ceiling follow the policy. */
    VANILLA_NETHER,
    /** Vanilla's flat or debug generator, or a subclass: left as it is. */
    FLAT_OR_DEBUG,
    /** Any other generator: completed from outside, or by itself as its profile says. */
    OTHER;

    /**
     * Returns the kind of a generator.
     *
     * @param generator the generator, or {@code null} where a world has none
     * @return the kind
     */
    public static GeneratorKind of(@Nullable IChunkGenerator generator) {
        if (generator == null) {
            return OTHER;
        }

        if (generator.getClass() == ChunkGeneratorOverworld.class) {
            return VANILLA_OVERWORLD;
        }

        if (generator.getClass() == ChunkGeneratorHell.class) {
            return VANILLA_NETHER;
        }

        return generator instanceof ChunkGeneratorFlat || generator instanceof ChunkGeneratorDebug
            ? FLAT_OR_DEBUG
            : OTHER;
    }
}
