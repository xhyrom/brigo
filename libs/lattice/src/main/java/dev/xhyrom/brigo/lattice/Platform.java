package dev.xhyrom.brigo.lattice;

import java.nio.file.Path;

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
}
