package sayys.ccapi.api.placement;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.api.CCAPI;

/** Reports a height range with no height once, since it is sampled for every chunk. */
final class EmptyHeightRanges {
    private static final Logger LOGGER = LogManager.getLogger(CCAPI.MOD_ID);
    private static final Set<HeightProvider> WARNED = ConcurrentHashMap.newKeySet();

    private EmptyHeightRanges() {}

    static void warn(HeightProvider provider) {
        if (WARNED.add(provider)) {
            LOGGER.warn("Empty height range: {}", provider);
        }
    }
}
