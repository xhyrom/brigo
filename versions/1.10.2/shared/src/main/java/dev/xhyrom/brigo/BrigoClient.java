package dev.xhyrom.brigo;

import dev.xhyrom.brigo.config.BrigoConfig;
import dev.xhyrom.brigo.lattice.Platform;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.nio.file.Path;
import java.util.ServiceLoader;

/**
 * Version adapter bootstrap shared by all 1.10.2 loader modules. The loader
 * entrypoint calls {@link #init()} to load its {@link Platform} implementation;
 * the client connection then initializes {@code BrigoRuntime} per connection.
 */
public final class BrigoClient {
    public static final String MOD_ID = "brigo";

    public static final TaggedLogger LOGGER = Logger.tag(MOD_ID);

    private static volatile Platform platform;

    public static void init() {
        Platform loaded = loadPlatform();
        platform = loaded;

        // Preserve the legacy startup config load; BrigoRuntime.init reloads
        // the same file whenever a connection establishes the runtime.
        Path configDir = loaded.configDir();
        if (configDir != null) {
            BrigoConfig.load(configDir.resolve("brigo.properties"));
        }

        LOGGER.info("Brigo initialized (Minecraft {}, loader {}).",
                loaded.minecraftVersion(), loaded.loaderId());
    }

    public static Platform platform() {
        return platform;
    }

    private static Platform loadPlatform() {
        for (Platform candidate : ServiceLoader.load(Platform.class)) {
            if (candidate != null) {
                return candidate;
            }
        }
        throw new IllegalStateException("No Brigo Platform service found");
    }

    private BrigoClient() {
    }
}
