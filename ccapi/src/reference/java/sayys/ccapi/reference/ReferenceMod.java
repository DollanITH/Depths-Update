package sayys.ccapi.reference;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

import sayys.ccapi.api.generation.GeneratorProfile;
import sayys.ccapi.api.generation.GeneratorProfiles;
import sayys.ccapi.api.height.HeightLayoutProviders;

/**
 * A world type built on Caves &amp; Cliffs API's generator API at every level: a profile, a height per world from its
 * options, the generation steps and a surface estimate. For development runs only.
 */
@Mod(
    modid = "ccapi_reference",
    name = "Caves & Cliffs API Reference Generator",
    version = "1.0",
    dependencies = "required-after:ccapi"
)
public class ReferenceMod {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        new ReferenceWorldType();

        GeneratorProfiles.register(
            ReferenceChunkGenerator.class,
            GeneratorProfile.builder()
                .fillsDepth(true)
                .placesBedrock(true)
                .runsUnderground(true)
                .surface(world -> ReferenceTerrain.of(world)::heightAt)
                .build()
        );
        HeightLayoutProviders.register(ReferenceWorldType.NAME, new ReferenceHeights());
    }
}
