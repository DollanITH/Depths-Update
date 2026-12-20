package sayys.ccapi.platform.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.api.placement.HostStones;
import sayys.ccapi.api.util.BlockSet;

class OreVariantMapTest {
    private static final ResourceLocation ID = new ResourceLocation("orevarianttest", "slate");
    private static IBlockState granite;
    private static IBlockState coarseDirt;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        granite = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.GRANITE);
        coarseDirt = Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);
    }

    private static Map<String, String> variants() {
        Map<String, String> variants = new LinkedHashMap<>();
        variants.put("minecraft:coal_ore", "minecraft:obsidian");
        variants.put("minecraft:stone:1", "minecraft:dirt:1");
        variants.put("minecraft:iron_ore", "nomod:deepslate_iron_ore");
        variants.put("nomod:tin_ore", "minecraft:dirt");

        return variants;
    }

    @Test
    void oresTakeTheirVariantAndTheRestStayAsTheyAre() {
        OreVariantMap map = new OreVariantMap(ID, variants());

        for (int pass = 0; pass < 2; pass++) {
            assertSame(Blocks.OBSIDIAN.getDefaultState(), map.apply(Blocks.COAL_ORE.getDefaultState()));
            assertSame(coarseDirt, map.apply(granite));
            assertSame(Blocks.STONE.getDefaultState(), map.apply(Blocks.STONE.getDefaultState()));
            // The variant's mod is absent: the ore stays as it is.
            assertSame(Blocks.IRON_ORE.getDefaultState(), map.apply(Blocks.IRON_ORE.getDefaultState()));
            assertSame(Blocks.GOLD_ORE.getDefaultState(), map.apply(Blocks.GOLD_ORE.getDefaultState()));

            // The same answers once resolved.
            map.resolve();
        }
    }

    @Test
    void theMapPrintsInOrderAndRefusesEmptiness() {
        OreVariantMap map = new OreVariantMap(ID, variants());

        assertEquals(
            "minecraft:coal_ore -> minecraft:obsidian, minecraft:stone:1 -> minecraft:dirt:1, "
                + "minecraft:iron_ore -> nomod:deepslate_iron_ore, nomod:tin_ore -> minecraft:dirt",
            map.toString()
        );
        assertThrows(IllegalArgumentException.class, () -> new OreVariantMap(ID, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new OreVariantMap(ID, Map.of(" ", "minecraft:dirt")));
    }

    @Test
    void aHostGivenAsValuesIsFoundAndPrinted() {
        HostStones.register(ID, BlockSet.of("minecraft:obsidian"), Map.of("minecraft:coal_ore", "minecraft:dirt:1"));

        HostStones.Host host = HostStones.find(Blocks.OBSIDIAN.getDefaultState());
        assertEquals(ID, host.id());
        assertSame(coarseDirt, host.variant().apply(Blocks.COAL_ORE.getDefaultState()));

        Registrations.Registration registration = Registrations.all()
            .stream()
            .filter(candidate -> candidate.kind() == Registrations.Kind.HOST_STONE && candidate.id().equals(ID))
            .findFirst()
            .orElseThrow();
        assertEquals(
            "host=[minecraft:obsidian] variants=[minecraft:coal_ore -> minecraft:dirt:1]",
            registration.details()
        );
    }
}
