package sayys.depthsupdate.registry;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.statemap.StateMap;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import sayys.depthsupdate.Reference;
import sayys.depthsupdate.block.WaterloggableBlock;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = Reference.MOD_ID, value = Side.CLIENT)
public class RegistryHandlerClient {
    @SubscribeEvent
    public static void registerModels(ModelRegistryEvent event) {
        RegistryHandler.registerModelsCommon(event);

        // The contained fluid is rendered by Waterlogged, so the host block model ignores this state property.
        // StateMap is client-only and must remain in this client event handler.
        for (Block block : Block.REGISTRY) {
            if (block instanceof WaterloggableBlock) {
                ModelLoader.setCustomStateMapper(block,
                        new StateMap.Builder().ignore(WaterloggableBlock.WATERLOGGED).build());
            }
        }
    }
}
