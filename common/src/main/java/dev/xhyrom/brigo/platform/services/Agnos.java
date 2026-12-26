package dev.xhyrom.brigo.platform.services;

import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;

public interface Agnos {
    boolean isModLoaded(@NotNull String modId);
    @NotNull Path configDir();
}
