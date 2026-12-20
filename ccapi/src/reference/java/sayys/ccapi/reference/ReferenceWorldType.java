package sayys.ccapi.reference;

import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.gen.IChunkGenerator;

/** The reference world type; its generator options are read by {@link ReferenceOptions}. */
public class ReferenceWorldType extends WorldType {
    /** The name of the world type, as {@code level-type} and the height provider take it. */
    public static final String NAME = "ccapi_reference";

    public ReferenceWorldType() {
        super(NAME);
    }

    @Override
    public IChunkGenerator getChunkGenerator(World world, String generatorOptions) {
        return new ReferenceChunkGenerator(world);
    }
}
