package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.platform.services.Agnos;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;

public class OrnitheAgnos implements Agnos {
    @Override
    public boolean isModLoaded(@NotNull String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public @NotNull Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }
}
