package dev.xhyrom.brigo.config;

import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.platform.Services;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class BrigoConfig {
    private static final String DEFAULT_CONTENT = ""
            + "# Brigo client configuration\n"
            + "# Changes take effect after restarting the game.\n"
            + "\n"
            + "# Master switch for Brigo chat suggestions.\n"
            + "enabled=true\n"
            + "\n"
            + "# Show suggestions automatically while typing (false = only on Tab).\n"
            + "suggestions.auto-open=true\n"
            + "\n"
            + "# Maximum number of visible suggestion rows (1-30).\n"
            + "suggestions.line-limit=10\n"
            + "\n"
            + "# Anchor the suggestion list to the bottom of the chat screen.\n"
            + "suggestions.anchor-bottom=true\n"
            + "\n"
            + "# Background color as decimal, 0xAARRGGBB or #RRGGBB.\n"
            + "suggestions.fill-color=-805306368\n"
            + "\n"
            + "# Preview the selected suggestion inline in the input field.\n"
            + "suggestions.ghost-preview=true\n"
            + "\n"
            + "# Show command usage/error hints when no suggestions are visible.\n"
            + "suggestions.show-usage=true\n"
            + "\n"
            + "# Ask the server for suggestions on generic string arguments.\n"
            + "# Turning this off keeps only local/client-side suggestions.\n"
            + "suggestions.ask-server=true\n";

    private static final int DEFAULT_FILL_COLOR = -805306368;

    private static boolean enabled = true;
    private static boolean autoOpen = true;
    private static int lineLimit = 10;
    private static boolean anchorToBottom = true;
    private static int fillColor = DEFAULT_FILL_COLOR;
    private static boolean ghostPreview = true;
    private static boolean showUsage = true;
    private static boolean askServer = true;

    private BrigoConfig() {
    }

    public static void load() {
        try {
            load(Services.AGNOS.configDir().resolve("brigo.properties"));
        } catch (Throwable t) {
            BrigoClient.LOGGER.warn("Could not load Brigo configuration, using defaults", t);
            applyDefaults();
        }
    }

    public static void load(Path file) {
        Properties properties = new Properties();
        boolean created = false;

        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }

            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    properties.load(in);
                }
            } else {
                try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                    writer.write(DEFAULT_CONTENT);
                }
                created = true;
            }
        } catch (IOException e) {
            BrigoClient.LOGGER.warn("Failed to read Brigo configuration from {}", file, e);
        }

        enabled = readBoolean(properties, "enabled", true);
        autoOpen = readBoolean(properties, "suggestions.auto-open", true);
        lineLimit = clamp(readInt(properties, "suggestions.line-limit", 10), 1, 30);
        anchorToBottom = readBoolean(properties, "suggestions.anchor-bottom", true);
        fillColor = parseColor(properties.getProperty("suggestions.fill-color"), DEFAULT_FILL_COLOR);
        ghostPreview = readBoolean(properties, "suggestions.ghost-preview", true);
        showUsage = readBoolean(properties, "suggestions.show-usage", true);
        askServer = readBoolean(properties, "suggestions.ask-server", true);

        if (created) {
            BrigoClient.LOGGER.info("Created default Brigo configuration at {}", file);
        } else {
            BrigoClient.LOGGER.debug("Loaded Brigo configuration from {}", file);
        }
    }

    private static void applyDefaults() {
        enabled = true;
        autoOpen = true;
        lineLimit = 10;
        anchorToBottom = true;
        fillColor = DEFAULT_FILL_COLOR;
        ghostPreview = true;
        showUsage = true;
        askServer = true;
    }

    private static boolean readBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        value = value.trim();
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return fallback;
    }

    private static int readInt(Properties properties, String key, int fallback) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int parseColor(String value, int fallback) {
        if (value == null) return fallback;
        value = value.trim();
        if (value.isEmpty()) return fallback;

        try {
            if (value.charAt(0) == '#') {
                String hex = value.substring(1);
                if (hex.length() == 6) hex = "FF" + hex;
                if (hex.length() != 8) return fallback;
                return (int) Long.parseLong(hex, 16);
            }
            if (value.startsWith("0x") || value.startsWith("0X")) {
                return (int) Long.parseLong(value.substring(2), 16);
            }
            return (int) Long.parseLong(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean isAutoOpen() {
        return autoOpen;
    }

    public static int getLineLimit() {
        return lineLimit;
    }

    public static boolean isAnchorToBottom() {
        return anchorToBottom;
    }

    public static int getFillColor() {
        return fillColor;
    }

    public static boolean isGhostPreview() {
        return ghostPreview;
    }

    public static boolean isShowUsage() {
        return showUsage;
    }

    public static boolean isAskServer() {
        return askServer;
    }
}
