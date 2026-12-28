package dev.xhyrom.brigo.platform;

import dev.xhyrom.brigo.lattice.Platform;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.lattice.OrnitheCommands;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

public class OrnithePlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.12.2";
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
    public Collection<String> clientCommandNames(Object connection) {
        return OrnitheCommands.clientCommandNames(connection);
    }

    @Override
    public Collection<String> serverCommandNames(Object player) {
        return OrnitheCommands.serverCommandNames(player);
    }

    @Override
    public CompletableFuture<Suggestions> clientCommandSuggestions(Object connection, String command) {
        return OrnitheCommands.clientCommandSuggestions(connection, command);
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }
}
