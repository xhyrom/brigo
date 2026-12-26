package dev.xhyrom.brigo.version;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Temporary build-matrix probe; removed in Task 12.
 */
public final class VersionMarker {
    public static final String MINECRAFT_VERSION = "1.10.2";
    public static final String LOADER_ID = resolveLoaderId();

    private static String resolveLoaderId() {
        try (InputStream stream = VersionMarker.class.getResourceAsStream("/brigo-target.properties")) {
            if (stream != null) {
                Properties properties = new Properties();
                properties.load(stream);
                String loader = properties.getProperty("loader");
                if (loader != null && !loader.isEmpty()) {
                    return loader;
                }
            }
        } catch (IOException ignored) {
            // Fall through to the unknown marker below.
        }
        return "unknown";
    }

    private VersionMarker() {
    }
}
