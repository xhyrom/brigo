package dev.xhyrom.brigo.compat;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

public interface CompatMod {
    String identifier();

    Collection<String> commands();

    /**
     * Optional aliases keyed by command class name.
     */
    default Map<String, Collection<String>> aliases() {
        return Collections.emptyMap();
    }
}
