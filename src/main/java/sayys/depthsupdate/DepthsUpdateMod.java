package sayys.depthsupdate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.BiomeDesert;
import net.minecraft.world.biome.BiomeSwamp;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLConstructionEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;

import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.Dimensions;
import sayys.ccapi.api.feature.FossilFeature;
import sayys.ccapi.api.generation.BaseStone;
import sayys.ccapi.api.material.MaterialCondition;
import sayys.ccapi.api.material.MaterialRule;
import sayys.ccapi.api.material.MaterialRules;
import sayys.ccapi.api.placement.HostStones;
import sayys.ccapi.api.placement.BiomeFilter;
import sayys.ccapi.api.placement.FeatureReach;
import sayys.ccapi.api.placement.FeatureScope;
import sayys.ccapi.api.placement.GenerationStep;
import sayys.ccapi.api.placement.HeightRangePlacement;
import sayys.ccapi.api.placement.InSquarePlacement;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacedFeatures;
import sayys.ccapi.api.placement.RarityFilter;
import sayys.ccapi.api.placement.VerticalAnchor;
import sayys.ccapi.api.policy.Policies;
import sayys.ccapi.api.policy.PolicyKeys;
import sayys.ccapi.api.underground.VanillaFeature;
import sayys.ccapi.platform.compat.spongeforge.ExtendedBlockWrite;

import sayys.depthsupdate.command.ScanCommand;
import sayys.depthsupdate.core.HeightManager;
import sayys.depthsupdate.proxy.IProxy;
import sayys.depthsupdate.registry.RegistryHandler;
import sayys.depthsupdate.remaper.Remaper;
import sayys.depthsupdate.util.BlockUtils;
import sayys.depthsupdate.world.generation.AmethystGeodeGenerator;
import sayys.depthsupdate.world.generation.DripstoneCavesGenerator;
import sayys.depthsupdate.world.generation.LushCavesGenerator;

@Mod(
    modid = Reference.MOD_ID,
    name = Reference.MOD_NAME,
    version = Reference.VERSION,
    dependencies = "required-after:ccapi@[0.1.0,);required-after:waterlogged"
)
public class DepthsUpdateMod {
    public static final Logger LOGGER = LogManager.getLogger(Reference.MOD_NAME);

    @SidedProxy(
        modId = Reference.MOD_ID,
        clientSide = "sayys.depthsupdate.proxy.ClientProxy",
        serverSide = "sayys.depthsupdate.proxy.CommonProxy"
    )
    public static IProxy proxy;

    /**
     * <a href="https://cleanroommc.com/wiki/forge-mod-development/event#overview">
     * Take a look at how many FMLStateEvents you can listen to via
     * the @Mod.EventHandler annotation here
     * </a>
     */
    @Mod.EventHandler
    @SideOnly(Side.CLIENT)
    public void construct(@NonNull FMLConstructionEvent event) {
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOGGER.info("Hello From {}!", Reference.MOD_NAME);
        LOGGER.info("Proxy is {}", proxy);
        HeightManager.configureCCAPIPolicyDefaults();
        registerDeepslateStrata();
        registerDeepslateOreVariants();
        Remaper.registerFixable();
        ExtendedBlockWrite.registerTransformer((world, pos, oldState, requestedState) ->
                pos.getY() < 0 || BlockUtils.isDeepslate(oldState)
                        ? BlockUtils.getDeepslateVariant(requestedState)
                        : requestedState);
    }

    private static void registerDeepslateStrata() {
        ResourceLocation id = new ResourceLocation(Reference.MOD_ID, "deepslate_strata");
        ResourceLocation random = new ResourceLocation("minecraft", "deepslate");
        int maxY = DepthsUpdateConfig.deepslateMaxY;
        int transitionRange = Math.max(0, DepthsUpdateConfig.deepslateTransitionRange);

        BaseStone.register(new ResourceLocation(Reference.MOD_ID, "deepslate"), BlockUtils::isDeepslate);

        MaterialRule rule = setup -> {
            MaterialCondition.Test deepslateBand = MaterialCondition.verticalGradient(
                    random,
                    VerticalAnchor.absolute(maxY - transitionRange),
                    VerticalAnchor.absolute(maxY))
                    .compile(setup);
            IBlockState deepslate = BlockUtils.getDeepslateBlockState();

            return (context, x, y, z) -> deepslateBand.test(context, x, y, z) ? deepslate : null;
        };

        MaterialRules.register(id, MaterialRules.Stage.STRATA, rule, Dimensions.matching(CCAPI::isHeightExtended));
    }

    private static void registerDeepslateOreVariants() {
        HostStones.register(
                new ResourceLocation(Reference.MOD_ID, "deepslate_ore_variants"),
                state -> DepthsUpdateConfig.REGISTRY.enableDeepslateFamily && BlockUtils.isDeepslate(state),
                BlockUtils::getDeepslateVariant);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        RegistryHandler.init();

        LushCavesGenerator.register();
        DripstoneCavesGenerator.register();
        AmethystGeodeGenerator.register();
        registerFossils();
    }

    private static void registerFossils() {
        FeatureScope fossilBiomes = FeatureScope.dimensions(0)
                .withBiomes(biome -> biome instanceof BiomeDesert || biome instanceof BiomeSwamp);
        PlacedFeatures.register(
                new ResourceLocation(Reference.MOD_ID, "fossil_upper"),
                GenerationStep.UNDERGROUND_STRUCTURES,
                PlacedFeature.of(
                        FossilFeature.coal(),
                        RarityFilter.onAverageOnceEvery(64),
                        InSquarePlacement.spread(),
                        HeightRangePlacement.uniform(VerticalAnchor.absolute(0), VerticalAnchor.top()),
                        BiomeFilter.biome()),
                fossilBiomes,
                FeatureReach.REGION);
        PlacedFeatures.register(
                new ResourceLocation(Reference.MOD_ID, "fossil_lower"),
                GenerationStep.UNDERGROUND_STRUCTURES,
                PlacedFeature.of(
                        FossilFeature.diamonds(DepthsUpdateConfig.REGISTRY.enableDeepslateFamily
                                ? BlockUtils.getDeepslateBlockState()
                                : Blocks.DIAMOND_ORE.getDefaultState()),
                        RarityFilter.onAverageOnceEvery(64),
                        InSquarePlacement.spread(),
                        HeightRangePlacement.uniform(VerticalAnchor.bottom(), VerticalAnchor.absolute(-8)),
                        BiomeFilter.biome()),
                fossilBiomes,
                FeatureReach.REGION);
        Policies.dimension(0).set(PolicyKeys.feature(VanillaFeature.FOSSILS), false);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new ScanCommand());
    }
}
