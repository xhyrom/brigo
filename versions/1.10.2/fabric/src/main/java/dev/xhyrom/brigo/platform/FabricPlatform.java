package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.lattice.Platform;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public class FabricPlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.10.2";
    }

    @Override
    public String loaderId() {
        return "fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }
}
