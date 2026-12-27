package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.lattice.Platform;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.nio.file.Path;

public class ForgePlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.11.2";
    }

    @Override
    public String loaderId() {
        return "forge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return Loader.isModLoaded(modId);
    }

    @Override
    public Path configDir() {
        File dir = Loader.instance().getConfigDir();
        if (dir == null) dir = new File("config");
        return dir.toPath();
    }
}
