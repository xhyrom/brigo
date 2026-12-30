package dev.xhyrom.brigo.core;

import org.spongepowered.asm.service.IGlobalPropertyService;

import java.util.HashMap;
import java.util.Map;

/**
 * Mixin's bundled LaunchWrapper Blackboard reads Launch.blackboard, which
 * only exists in later LaunchWrapper releases than Minecraft 1.5.2 ships.
 */
@SuppressWarnings("unused")
public final class BrigoGlobalProperties implements IGlobalPropertyService {
    private static final Map<String, Object> PROPERTIES = new HashMap<String, Object>();

    public static void put(String key, Object value) {
        PROPERTIES.put(key, value);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(String key) {
        return (T) PROPERTIES.get(key);
    }

    @Override
    public void setProperty(String key, Object value) {
        PROPERTIES.put(key, value);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(String key, T defaultValue) {
        Object value = PROPERTIES.get(key);
        return value != null ? (T) value : defaultValue;
    }

    @Override
    public String getPropertyString(String key, String defaultValue) {
        Object value = PROPERTIES.get(key);
        return value != null ? value.toString() : defaultValue;
    }
}
