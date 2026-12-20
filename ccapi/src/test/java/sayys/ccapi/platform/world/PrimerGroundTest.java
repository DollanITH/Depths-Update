package sayys.ccapi.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.world.chunk.ChunkPrimer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import sayys.ccapi.core.PrimerGeometry;

/** The ground search against vanilla's own, which unit tests run without the Mixin. */
class PrimerGroundTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void findsWhatVanillaFinds() {
        ChunkPrimer primer = new ChunkPrimer();
        Random random = new Random(42L);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                if (random.nextInt(8) != 0) {
                    primer.setBlockState(x, random.nextInt(255), z, Blocks.END_STONE.getDefaultState());
                }
            }
        }

        for (int x = 0; x < 16; x++) {
            // Vanilla reads past its array for the last column.
            for (int z = 0; z < (x == 15 ? 15 : 16); z++) {
                assertEquals(
                    primer.findGroundBlockIdx(x, z),
                    PrimerGround.find(primer, PrimerGeometry.VANILLA, x, z),
                    "column " + x + " " + z
                );
            }
        }
    }
}
