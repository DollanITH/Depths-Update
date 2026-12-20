package sayys.ccapi.platform.client;

import net.minecraft.world.World;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The dark box {@code RenderGlobal#renderSky} draws around the camera below the horizon.
 *
 * <p>Vanilla sizes it as {@code top = -(eyeY - horizon + 65)}, which keeps its top below the
 * horizon only while the eyes are above about {@code y = -2}: below that, the box rises over the
 * sky and covers it more the deeper the camera goes. Counting {@code eyeY} from the bottom of the
 * world keeps the vanilla look at the same distance from the floor.</p>
 */
public final class SkyBox {
    private SkyBox() {}

    /**
     * Adjusts the constant {@code 65.0} of the box height to the bottom of the world.
     *
     * @param original the vanilla constant
     * @param world the rendered world
     * @return the constant, raised by the depth of the world below {@code y = 0}
     */
    public static double heightConstant(double original, @Nullable World world) {
        return original - HeightManager.getMinY(world);
    }
}
