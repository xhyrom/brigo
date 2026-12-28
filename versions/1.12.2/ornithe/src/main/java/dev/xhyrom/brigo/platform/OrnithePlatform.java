package dev.xhyrom.brigo.platform;

import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.lattice.ExternalCommandSuggestions;
import dev.xhyrom.brigo.lattice.ExternalSuggestions;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.ornithe.OrnitheCommands;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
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
        if (!FabricLoader.getInstance().isModLoaded("osl-commands")) {
            return Collections.emptyList();
        }
        return OrnitheCommands.clientCommandNames(connection);
    }

    @Override
    public Collection<String> serverCommandNames(Object player) {
        if (!FabricLoader.getInstance().isModLoaded("osl-commands")) {
            return Collections.emptyList();
        }
        return OrnitheCommands.serverCommandNames(player);
    }

    @Override
    public CompletableFuture<Suggestions> clientCommandSuggestions(Object connection, String command) {
        if (!FabricLoader.getInstance().isModLoaded("osl-commands")) {
            return null;
        }
        CompletableFuture<ExternalCommandSuggestions> pending =
                OrnitheCommands.clientCommandSuggestions(connection, command);
        return pending == null ? null : pending.thenApply(ExternalSuggestions::fromCommandSuggestions);
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }
}
