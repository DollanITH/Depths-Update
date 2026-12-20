package sayys.ccapi.platform.mixin;

import sayys.ccapi.api.mixin.MixinToggles;
import sayys.ccapi.platform.config.CCAPIConfig;

/**
 * Toggles of the Mixins of Caves & Cliffs API.
 */
public final class EngineMixins {
    /** Toggles backed by {@link CCAPIConfig#MIXINS}. */
    public static final MixinToggles TOGGLES = new MixinToggles(CCAPIConfig.MIXINS);

    private EngineMixins() {}
}
