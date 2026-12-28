package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.lattice.Platform;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public class ForgePlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.10.2";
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
    public Collection<String> clientCommandNames(Object connection) {
        Set<String> names = new LinkedHashSet<>();
        try {
            for (Object key : ClientCommandHandler.instance.getCommands().keySet()) {
                if (key instanceof String) names.add((String) key);
            }
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
        return names;
    }

    @Override
    public Path configDir() {
        File dir = Loader.instance().getConfigDir();
        if (dir == null) dir = new File("config");
        return dir.toPath();
    }
}
