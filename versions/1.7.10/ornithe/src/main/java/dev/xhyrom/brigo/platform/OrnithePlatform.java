package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.lattice.Platform;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

public class OrnithePlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.7.10";
    }

    @Override
    public String loaderId() {
        return "ornithe";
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
