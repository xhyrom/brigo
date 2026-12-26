package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.platform.services.Agnos;
import net.minecraftforge.fml.common.Loader;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.nio.file.Path;

public class ForgeAgnos implements Agnos {
    @Override
    public boolean isModLoaded(@NotNull String modId) {
        return Loader.isModLoaded(modId);
    }

    @Override
    public @NotNull Path configDir() {
        File dir = Loader.instance().getConfigDir();
        if (dir == null) dir = new File("config");
        return dir.toPath();
    }
}
