package sayys.ccapi.core.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.policy.PolicyKey;
import sayys.ccapi.api.policy.PolicyType;
import sayys.ccapi.api.policy.PolicyValues;
import sayys.ccapi.api.policy.UndergroundPolicy;
import sayys.ccapi.api.util.BlockSpec;

class PolicyResolverTest {
    private static final PolicyKey<Integer> LEVEL = PolicyKey.of(
        new ResourceLocation("test", "fluids/level"),
        PolicyType.INTEGER,
        7,
        ""
    );
    private static final PolicyKey<String> FILL = PolicyKey.ranged(
        new ResourceLocation("test", "fluids/fill"),
        PolicyType.of("text", value -> value, value -> value),
        "air",
        ""
    );

    private static UndergroundPolicy resolve(PolicyValues... sources) {
        return PolicyResolver.resolve(List.of(sources), List.of(LEVEL, FILL), -64, 384);
    }

    @Test
    void defaultsApplyWithoutSources() {
        UndergroundPolicy policy = resolve();

        assertEquals(7, policy.get(LEVEL));
        assertEquals("air", policy.get(FILL, 0));
    }

    @Test
    void moreSpecificSourcesWin() {
        PolicyValues dimensionConfig = new PolicyValues();
        PolicyValues dimensionCode = new PolicyValues();
        PolicyValues global = new PolicyValues();
        global.set(LEVEL, 1);
        dimensionCode.set(LEVEL, 2);

        assertEquals(2, resolve(dimensionConfig, dimensionCode, global).get(LEVEL));

        dimensionConfig.set(LEVEL, 3);

        assertEquals(3, resolve(dimensionConfig, dimensionCode, global).get(LEVEL));
        assertEquals(1, resolve(new PolicyValues(), new PolicyValues(), global).get(LEVEL));
    }

    @Test
    void rangesWinWithinTheirSourceAndLaterRangesWin() {
        PolicyValues source = new PolicyValues();
        source.set(FILL, "water");
        source.setRange(FILL, -64, -41, "lava");
        source.setRange(FILL, -50, -45, "magma");

        UndergroundPolicy policy = resolve(source);

        assertEquals("lava", policy.get(FILL, -64));
        assertEquals("magma", policy.get(FILL, -48));
        assertEquals("lava", policy.get(FILL, -41));
        assertEquals("water", policy.get(FILL, -40));
        assertEquals("water", policy.get(FILL));
    }

    @Test
    void wholeValuesOfMoreSpecificSourcesHideRangesOfLessSpecificOnes() {
        PolicyValues dimension = new PolicyValues();
        PolicyValues global = new PolicyValues();
        global.setRange(FILL, -64, 0, "lava");
        UndergroundPolicy onlyGlobal = resolve(dimension, global);

        assertEquals("lava", onlyGlobal.get(FILL, -10));
        assertEquals("air", onlyGlobal.get(FILL, 10));

        dimension.set(FILL, "water");

        assertEquals("water", resolve(dimension, global).get(FILL, -10));
    }

    @Test
    void heightsOutsideTheWorldTakeTheNearestEdge() {
        PolicyValues source = new PolicyValues();
        source.setRange(FILL, -64, -64, "bottom");
        source.setRange(FILL, 319, 400, "top");
        UndergroundPolicy policy = resolve(source);

        assertEquals("bottom", policy.get(FILL, -200));
        assertEquals("top", policy.get(FILL, 1000));
    }

    @Test
    void keysOutsideTheResolvedSetResolveOnFirstUse() {
        PolicyKey<Boolean> late = PolicyKey.of(new ResourceLocation("test", "late"), PolicyType.BOOLEAN, false, "");
        PolicyValues source = new PolicyValues();
        source.set(late, true);

        assertTrue(resolve(source).get(late));
    }

    @Test
    void unrangedKeysRejectRanges() {
        assertThrows(IllegalArgumentException.class, () -> new PolicyValues().setRange(LEVEL, 0, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> new PolicyValues().setRange(FILL, 5, 1, "x"));
    }

    @Test
    void textEntriesReadWholeValuesAndRanges() {
        PolicyValues source = new PolicyValues();
        List<String> errors = new ArrayList<>();

        PolicyText.readEntries(source, FILL, List.of("water", " -64 .. -41 = lava", "1..x=bad"), errors);
        PolicyText.readValue(source, LEVEL, "twelve", errors);

        assertEquals(Optional.of("water"), source.value(FILL));
        assertEquals(List.of(new PolicyValues.Range<>(-64, -41, "lava")), source.ranges(FILL));
        assertEquals(Optional.empty(), source.value(LEVEL));
        assertEquals(2, errors.size(), errors.toString());
        assertEquals("-64..-41=lava", PolicyText.printRange(FILL, source.ranges(FILL).getFirst()));
    }

    @Test
    void typesReadWhatTheyPrint() {
        assertEquals(OptionalInt.empty(), PolicyType.AUTO_INTEGER.parse("Auto"));
        assertEquals("auto", PolicyType.AUTO_INTEGER.print(OptionalInt.empty()));
        assertEquals(
            OptionalInt.of(-54),
            PolicyType.AUTO_INTEGER.parse(PolicyType.AUTO_INTEGER.print(OptionalInt.of(-54)))
        );
        assertEquals(Optional.empty(), PolicyType.OPTIONAL_BLOCK.parse(" "));
        assertEquals(
            "minecraft:stone:3",
            PolicyType.OPTIONAL_BLOCK.print(Optional.of(new BlockSpec("minecraft:stone", 3)))
        );
        assertEquals(
            Optional.of(new BlockSpec("minecraft:water", BlockSpec.NO_META)),
            PolicyType.OPTIONAL_BLOCK.parse("minecraft:water")
        );
        assertEquals(Boolean.TRUE, PolicyType.BOOLEAN.parse(" TRUE "));
        assertThrows(IllegalArgumentException.class, () -> PolicyType.BOOLEAN.parse("yes"));
        assertEquals(0.25, PolicyType.DECIMAL.parse("0.25"));
        assertEquals(Thread.State.NEW, PolicyType.enumType(Thread.State.class).parse("new"));
    }

    @Test
    void keysMapOntoCategoriesAndNames() {
        assertEquals("test.fluids", LEVEL.category());
        assertEquals("level", LEVEL.name());

        PolicyKey<Boolean> top = PolicyKey.of(new ResourceLocation("test", "flag"), PolicyType.BOOLEAN, false, "");

        assertEquals("test", top.category());
        assertEquals("flag", top.name());
        assertThrows(
            IllegalArgumentException.class,
            () -> PolicyKey.of(new ResourceLocation("test", "a//b"), PolicyType.BOOLEAN, false, "")
        );
    }
}
