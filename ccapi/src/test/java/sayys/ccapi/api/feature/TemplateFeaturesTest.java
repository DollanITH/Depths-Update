package sayys.ccapi.api.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TemplateFeaturesTest {
    private static final BlockPos SIZE = new BlockPos(9, 5, 13);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void templatesAreCentredInEveryRotation() {
        assertEquals(new Vec3i(-4, 0, -6), TemplateFeature.centreOffset(Rotation.NONE, SIZE));
        assertEquals(new Vec3i(6, 0, -4), TemplateFeature.centreOffset(Rotation.CLOCKWISE_90, SIZE));
        assertEquals(new Vec3i(4, 0, 6), TemplateFeature.centreOffset(Rotation.CLOCKWISE_180, SIZE));
        assertEquals(new Vec3i(-6, 0, 4), TemplateFeature.centreOffset(Rotation.COUNTERCLOCKWISE_90, SIZE));

        for (Rotation rotation : Rotation.values()) {
            BlockPos offset = new BlockPos(TemplateFeature.centreOffset(rotation, SIZE));
            BlockPos near = Template.transformedBlockPos(new PlacementSettings().setRotation(rotation), BlockPos.ORIGIN)
                .add(offset);
            BlockPos far = Template.transformedBlockPos(
                new PlacementSettings().setRotation(rotation),
                SIZE.add(-1, -1, -1)
            ).add(offset);

            assertEquals(0, near.getX() + far.getX(), rotation + " centres X");
            assertEquals(0, near.getZ() + far.getZ(), rotation + " centres Z");
        }
    }

    @Test
    void processorsKeepDropAndReplaceBlocks() {
        Template.BlockInfo block = new Template.BlockInfo(BlockPos.ORIGIN, null, null);
        Random random = new Random(1L);
        int kept = 0;

        for (int i = 0; i < 10_000; i++) {
            kept += TemplateProcessor.integrity(0.1F).process(null, BlockPos.ORIGIN, block, random) != null ? 1 : 0;
        }

        assertTrue(kept > 900 && kept < 1100, "about a tenth is kept: " + kept);
        assertSame(block, TemplateProcessor.integrity(1.0F).process(null, BlockPos.ORIGIN, block, random));
        assertNull(TemplateProcessor.protect((world, pos) -> true).process(null, BlockPos.ORIGIN, block, random));
        assertSame(
            block,
            TemplateProcessor.protect((world, pos) -> false).process(null, BlockPos.ORIGIN, block, random)
        );

        Template.BlockInfo coal = new Template.BlockInfo(BlockPos.ORIGIN, Blocks.COAL_ORE.getDefaultState(), null);
        TemplateProcessor diamonds = TemplateProcessor.replace(
            state -> state.getBlock() == Blocks.COAL_ORE,
            Blocks.DIAMOND_ORE.getDefaultState()
        );
        assertEquals(
            Blocks.DIAMOND_ORE.getDefaultState(),
            diamonds.process(null, BlockPos.ORIGIN, coal, random).blockState
        );
        Template.BlockInfo bone = new Template.BlockInfo(BlockPos.ORIGIN, Blocks.BONE_BLOCK.getDefaultState(), null);
        assertSame(bone, diamonds.process(null, BlockPos.ORIGIN, bone, random));
        assertThrows(IllegalArgumentException.class, () -> TemplateProcessor.integrity(1.5F));
    }

    @Test
    void fossilListsMustPair() {
        ResourceLocation id = new ResourceLocation("fossils/fossil_spine_01");

        assertThrows(
            IllegalArgumentException.class,
            () -> new FossilFeature(List.of(id), List.of(), List.of(), List.of(), 4)
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> new FossilFeature(List.of(id), List.of(id), List.of(), List.of(), 8)
        );
    }

    @Test
    void lakesStayInsideTheirBoxAndDrawAsVanilla() {
        for (long seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            boolean[] grid = LakeFeature.shape(random);
            Random twin = new Random(seed);
            int spots = twin.nextInt(4) + 4;

            for (int i = 0; i < spots * 6; i++) {
                twin.nextDouble();
            }

            assertEquals(twin.nextLong(), random.nextLong(), "the shape draws one int and six doubles per ellipsoid");

            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = 0; y < 8; y++) {
                        boolean border = x == 0 || x == 15 || z == 0 || z == 15 || y == 0 || y == 7;

                        assertFalse(border && grid[LakeFeature.index(x, y, z)], "no lake on the box's border");
                    }
                }
            }
        }
    }
}
