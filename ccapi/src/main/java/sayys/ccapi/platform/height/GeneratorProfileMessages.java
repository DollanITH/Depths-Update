package sayys.ccapi.platform.height;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.event.FMLInterModComms;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;
import sayys.ccapi.api.generation.GeneratorProfile;
import sayys.ccapi.api.generation.GeneratorProfiles;

/** Generator profiles sent as IMC messages by mods that do not compile against Caves &amp; Cliffs API. */
public final class GeneratorProfileMessages {
    /** The key of a profile message. */
    public static final String KEY = "generator_profile";

    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);

    private GeneratorProfileMessages() {}

    /**
     * Registers the profiles of the received messages, each on behalf of its sender.
     *
     * @param event the event
     */
    public static void receive(FMLInterModComms.IMCEvent event) {
        for (FMLInterModComms.IMCMessage message : event.getMessages()) {
            if (message.key.equals(KEY)) {
                receive(message);
            }
        }
    }

    private static void receive(FMLInterModComms.IMCMessage message) {
        if (!message.isNBTMessage()) {
            LOGGER.error(
                "Ignoring a generator profile from {}: the message has to be an NBT compound",
                message.getSender()
            );

            return;
        }

        NBTTagCompound tag = message.getNBTValue();
        String className = tag.getString("generator");
        Class<?> generator;

        try {
            generator = Class.forName(className, false, GeneratorProfileMessages.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            LOGGER.error("Ignoring the generator profile of {} from {}: no such class", className, message.getSender());

            return;
        }

        if (!IChunkGenerator.class.isAssignableFrom(generator)) {
            LOGGER.error(
                "Ignoring the generator profile of {} from {}: not a chunk generator",
                className,
                message.getSender()
            );

            return;
        }

        GeneratorProfile profile = GeneratorProfile.builder()
            .fillsDepth(tag.getBoolean("fills_depth"))
            .placesBedrock(tag.getBoolean("places_bedrock"))
            .runsUnderground(tag.getBoolean("runs_underground"))
            .build();

        // Registered as the sender, so that a generator's own mod wins over others.
        Loader loader = Loader.instance();
        ModContainer active = loader.activeModContainer();
        ModContainer sender = loader.getIndexedModList().get(message.getSender());

        try {
            loader.setActiveModContainer(sender);
            GeneratorProfiles.register(generator.asSubclass(IChunkGenerator.class), profile);
        } finally {
            loader.setActiveModContainer(active);
        }
    }
}
