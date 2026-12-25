package dev.xhyrom.brigo.compat;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;

public interface CompatMod {
    @NotNull String identifier();
    Collection<String> commands();

    /**
     * Optional aliases keyed by command class name.
     */
    default Map<String, Collection<String>> aliases() {
        return Collections.emptyMap();
    }
}
