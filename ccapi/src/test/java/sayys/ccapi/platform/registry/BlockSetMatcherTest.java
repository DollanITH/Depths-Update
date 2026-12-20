package sayys.ccapi.platform.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.BiomeDictionary;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.biome.BiomeSet;
import sayys.ccapi.api.util.BlockSet;
import sayys.ccapi.api.util.BlockSpec;

class BlockSetMatcherTest {
    private static IBlockState stone;
    private static IBlockState granite;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        stone = Blocks.STONE.getDefaultState();
        granite = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE);
    }

    @Test
    void aNameWithoutMetadataMatchesEveryStateOfTheBlock() {
        BlockSet set = BlockSet.of("minecraft:stone");

        assertTrue(set.test(stone));
        assertTrue(set.test(granite));
        assertFalse(set.test(Blocks.DIRT.getDefaultState()));
    }

    @Test
    void aNameWithMetadataMatchesThatStateOnly() {
        BlockSet set = BlockSet.of("minecraft:stone:1");

        assertTrue(set.test(granite));
        assertFalse(set.test(stone));
        assertEquals(BlockSet.of("minecraft:stone@1"), set);
    }

    @Test
    void namesThatResolveToNothingMatchNothing() {
        BlockSetMatcher matcher = new BlockSetMatcher(
            "test",
            List.of(BlockSpec.parse("nomod:nothing"), BlockSpec.parse("minecraft:dirt:15")),
            List.of()
        );

        matcher.resolve();
        assertFalse(matcher.test(Blocks.AIR.getDefaultState()));
        assertFalse(matcher.test(Blocks.DIRT.getDefaultState()));
    }

    @Test
    void oreNamesMatchTheBlocksInTheDictionary() {
        AtomicInteger lookups = new AtomicInteger();
        BlockSetMatcher matcher = new BlockSetMatcher(
            "test",
            List.of(),
            List.of("stoneDeepslate", "missing"),
            name -> "stoneDeepslate".equals(name) ? 7 : -1,
            state -> {
                lookups.incrementAndGet();

                return state.getBlock() == Blocks.OBSIDIAN ? new int[]{3, 7} : new int[]{3};
            }
        );

        assertTrue(matcher.test(Blocks.OBSIDIAN.getDefaultState()));
        assertFalse(matcher.test(stone));

        // Once resolved, each state's answer is looked up once.
        matcher.resolve();
        lookups.set(0);
        assertTrue(matcher.test(Blocks.OBSIDIAN.getDefaultState()));
        assertTrue(matcher.test(Blocks.OBSIDIAN.getDefaultState()));
        assertFalse(matcher.test(stone));
        assertEquals(2, lookups.get());
    }

    @Test
    void resolvingKeepsTheAnswers() {
        BlockSetMatcher matcher = new BlockSetMatcher("test", List.of(BlockSpec.parse("minecraft:stone")), List.of());

        matcher.resolve();
        matcher.resolve();
        assertTrue(matcher.test(granite));
        assertFalse(matcher.test(Blocks.DIRT.getDefaultState()));
    }

    @Test
    void setsPrintCompareAndRefuseEmptiness() {
        BlockSet set = BlockSet.of("minecraft:stone", "minecraft:dirt:1").withOreNames("stoneDeepslate");

        assertEquals("minecraft:stone, minecraft:dirt:1, #stoneDeepslate", set.toString());
        assertEquals(List.of("stoneDeepslate"), set.oreNames());
        assertEquals(BlockSet.of("minecraft:stone", "minecraft:dirt:1").withOreNames("stoneDeepslate"), set);
        assertNotEquals(BlockSet.of("minecraft:stone"), set);
        assertThrows(IllegalArgumentException.class, () -> BlockSet.of(new String[0]));
        assertThrows(IllegalArgumentException.class, () -> BlockSet.of(" "));
        assertThrows(IllegalArgumentException.class, () -> BlockSet.ofOreNames(""));
    }

    @Test
    void biomeSetsMatchByIdObjectAndType() {
        assertTrue(BiomeSet.of(Biomes.DESERT).test(Biomes.DESERT));
        assertFalse(BiomeSet.of(Biomes.DESERT).test(Biomes.PLAINS));
        assertTrue(BiomeSet.of("minecraft:desert").test(Biomes.DESERT));
        assertFalse(BiomeSet.of("nomod:nothing").test(Biomes.DESERT));
        assertTrue(BiomeSet.ofTypes(BiomeDictionary.Type.SANDY).test(Biomes.DESERT));
        assertTrue(BiomeSet.ofTypeNames("sandy").test(Biomes.DESERT));
        assertFalse(BiomeSet.ofTypeNames("sandy").test(Biomes.PLAINS));
        assertFalse(BiomeSet.ofTypeNames("NO_SUCH_TYPE").test(Biomes.DESERT));
    }

    @Test
    void biomeSetsResolveAndPrint() {
        BiomeSetMatcher matcher = new BiomeSetMatcher(
            "test",
            List.of(new ResourceLocation("minecraft:desert"), new ResourceLocation("nomod:nothing")),
            List.of(),
            List.of(),
            List.of("cold", "no_such_type")
        );

        matcher.resolve();
        assertTrue(matcher.test(Biomes.DESERT));
        assertTrue(matcher.test(Biomes.ICE_PLAINS));
        assertFalse(matcher.test(Biomes.PLAINS));

        assertEquals("minecraft:desert", BiomeSet.of(Biomes.DESERT).toString());
        assertEquals("#MESA", BiomeSet.ofTypes(BiomeDictionary.Type.MESA).toString());
        assertEquals("#SANDY", BiomeSet.ofTypeNames("sandy").toString());
        assertThrows(IllegalArgumentException.class, BiomeSet::ofTypeNames);
    }

    @Test
    void theRegistriesResolveTrackedSetsWhenTheyClose() {
        ValueSets sets = new ValueSets();
        AtomicInteger resolved = new AtomicInteger();

        sets.track(resolved::incrementAndGet);
        assertEquals(0, resolved.get());
        sets.resolveAll();
        assertEquals(1, resolved.get());

        // A set made afterwards resolves at once.
        sets.track(resolved::incrementAndGet);
        assertEquals(2, resolved.get());
    }
}
