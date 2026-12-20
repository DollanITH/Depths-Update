package sayys.ccapi.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.feature.BlockReplacement;
import sayys.ccapi.api.feature.OreFeature;

class RuleTestTest {
    private static final BlockPos AT_10 = new BlockPos(0, 10, 0);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    /** A random that counts its floats and returns a fixed one. */
    private static final class CountingRandom extends Random {
        private final float value;
        private int floats;

        CountingRandom(float value) {
            this.value = value;
        }

        @Override
        public float nextFloat() {
            this.floats++;

            return this.value;
        }
    }

    private static IBlockState stone() {
        return Blocks.STONE.getDefaultState();
    }

    private static IBlockState granite() {
        return Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE);
    }

    @Test
    void blockTestsMatchAsVanillasTypes() {
        Random random = new CountingRandom(0.0F);

        assertTrue(RuleTest.alwaysTrue().test(Blocks.AIR.getDefaultState(), AT_10, random));
        assertTrue(
            RuleTest.matchesBlock(Blocks.STONE).test(granite(), AT_10, random),
            "block_match matches every state"
        );
        assertFalse(
            RuleTest.matchesState(stone()).test(granite(), AT_10, random),
            "blockstate_match matches one state"
        );
        assertTrue(RuleTest.matchesState(granite()).test(granite(), AT_10, random));
        assertTrue(RuleTest.matches(OreFeature.NATURAL_STONE).test(granite(), AT_10, random));
        assertFalse(RuleTest.matches(OreFeature.NATURAL_STONE).test(Blocks.DIRT.getDefaultState(), AT_10, random));
    }

    @Test
    void heightRangeIsInclusiveAndAbsolute() {
        RuleTest test = RuleTest.heightRange(0, 8);
        Random random = new Random(0);

        assertTrue(test.test(stone(), new BlockPos(0, 0, 0), random));
        assertTrue(test.test(stone(), new BlockPos(0, 8, 0), random));
        assertFalse(test.test(stone(), new BlockPos(0, 9, 0), random));
        assertFalse(test.test(stone(), new BlockPos(0, -1, 0), random));
    }

    @Test
    void randomMatchesDrawOnlyForTheirBlock() {
        CountingRandom random = new CountingRandom(0.4F);

        assertFalse(RuleTest.randomBlockMatch(Blocks.STONE, 0.5F).test(Blocks.DIRT.getDefaultState(), AT_10, random));
        assertEquals(0, random.floats, "another block draws nothing");
        assertTrue(RuleTest.randomBlockMatch(Blocks.STONE, 0.5F).test(granite(), AT_10, random));
        assertFalse(
            RuleTest.randomBlockMatch(Blocks.STONE, 0.4F).test(granite(), AT_10, random),
            "the chance is exclusive"
        );
        assertFalse(RuleTest.randomStateMatch(stone(), 0.5F).test(granite(), AT_10, random));
        assertTrue(RuleTest.randomStateMatch(granite(), 0.5F).test(granite(), AT_10, random));
        assertEquals(3, random.floats);
    }

    @Test
    void combinatorsStopAsVanillasDo() {
        CountingRandom random = new CountingRandom(0.0F);
        RuleTest draws = RuleTest.randomBlockMatch(Blocks.STONE, 1.0F);

        assertFalse(RuleTest.allOf(RuleTest.heightRange(0, 5), draws).test(stone(), AT_10, random));
        assertEquals(0, random.floats, "all_of stops at the first test that fails");
        assertTrue(RuleTest.anyOf(RuleTest.alwaysTrue(), draws).test(stone(), AT_10, random));
        assertEquals(0, random.floats, "any_of stops at the first test that matches");
        assertTrue(RuleTest.allOf(RuleTest.heightRange(0, 15), draws).test(stone(), AT_10, random));
        assertEquals(1, random.floats);
        assertFalse(RuleTest.not(RuleTest.alwaysTrue()).test(stone(), AT_10, random));
        assertTrue(RuleTest.allOf().test(stone(), AT_10, random), "all_of of nothing matches");
        assertFalse(RuleTest.anyOf().test(stone(), AT_10, random), "any_of of nothing matches nothing");
    }

    @Test
    void probabilitiesOutsideZeroToOneAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> RuleTest.randomBlockMatch(Blocks.STONE, 1.5F));
        assertThrows(IllegalArgumentException.class, () -> RuleTest.randomStateMatch(stone(), Float.NaN));
    }

    @Test
    void replacementsOfABlockTestKeepTheirMeaning() {
        BlockReplacement replacement = BlockReplacement.replace(
            OreFeature.NATURAL_STONE,
            Blocks.COAL_ORE.getDefaultState()
        );
        CountingRandom random = new CountingRandom(0.0F);

        assertTrue(replacement.target().test(granite(), AT_10, random));
        assertFalse(replacement.target().test(Blocks.DIRT.getDefaultState(), AT_10, random));
        assertEquals(0, random.floats, "a block test draws nothing, so existing ores generate as before");
    }
}
