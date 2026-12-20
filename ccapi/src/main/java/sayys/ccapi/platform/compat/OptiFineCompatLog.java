package sayys.ccapi.platform.compat;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import sayys.ccapi.Reference;

public final class OptiFineCompatLog {
    private static final Logger LOGGER = LogManager.getLogger(Reference.MOD_ID);
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private OptiFineCompatLog() {}

    public static void once(String what, Throwable error) {
        if (REPORTED.add(what)) {
            LOGGER.error("OptiFine compatibility: {} failed", what, error);
        }
    }
}
