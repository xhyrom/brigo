package dev.xhyrom.brigo.platform;

import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.lattice.ExternalSuggestions;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

public class ForgePlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.8.9";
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
        return ExternalSuggestions.commandNames(ClientCommandHandler.instance.getCommands());
    }

    @Override
    public CompletableFuture<Suggestions> clientCommandSuggestions(Object connection, String command) {
        return ExternalSuggestions.fromLegacyCommand(command, ClientCommandHandler.instance.getCommands(), input -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null) return Collections.emptyList();
            return ClientCommandHandler.instance.getTabCompletionOptions(mc.thePlayer, input, mc.thePlayer.getPosition());
        });
    }

    @Override
    public Path configDir() {
        File dir = Loader.instance().getConfigDir();
        if (dir == null) dir = new File("config");
        return dir.toPath();
    }
}
