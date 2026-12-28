package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.suggestion.Suggestions;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

/**
 * Loader-provided environment description. Implemented once per loader module
 * (Forge, Legacy Fabric, Ornithe) and consumed by {@link BrigoRuntime} at
 * startup.
 */
public interface Platform {
    /**
     * Minecraft version of the running game, for example {@code "1.12.2"}.
     */
    String minecraftVersion();

    /**
     * Loader identifier, for example {@code "forge"}, {@code "fabric"} or
     * {@code "ornithe"}.
     */
    String loaderId();

    /**
     * Directory holding the client configuration.
     */
    Path configDir();

    /**
     * Whether the mod with the given id is currently loaded.
     */
    boolean isModLoaded(String modId);

    /**
     * Names or aliases of client-side commands registered through a loader API
     * that bypasses vanilla command registration, such as Ornithe's OSL
     * Commands or Forge's {@code ClientCommandHandler}.
     *
     * <p>The connection is passed as a plain object so the shared libraries do
     * not need to depend on a Minecraft version or loader classes. Loaders
     * without a separate client command registry return an empty collection.</p>
     */
    default Collection<String> clientCommandNames(Object connection) {
        return Collections.emptyList();
    }

    /**
     * Names of server-side commands registered through a loader API that
     * bypasses vanilla command registration and are visible to the given
     * player, for example Ornithe's OSL Commands dispatcher.
     */
    default Collection<String> serverCommandNames(Object player) {
        return Collections.emptyList();
    }

    /**
     * Requests suggestions from a loader-specific client command provider for
     * the given command input. Returns {@code null} when the command is not
     * handled locally, so Brigo can fall back to server tab completion.
     */
    default CompletableFuture<Suggestions> clientCommandSuggestions(Object connection, String command) {
        return null;
    }
}
