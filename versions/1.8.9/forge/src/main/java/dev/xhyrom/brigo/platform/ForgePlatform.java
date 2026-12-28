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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
    public CompletableFuture<Suggestions> clientCommandSuggestions(Object connection, String command) {
        try {
            String input = stripLeadingSlash(command);
            String root = ExternalSuggestions.rootCommand(command);
            if (root.isEmpty() || !ClientCommandHandler.instance.getCommands().containsKey(root)) {
                return null;
            }

            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null) return null;

            List<String> completions = ClientCommandHandler.instance.getTabCompletionOptions(mc.thePlayer, input, mc.thePlayer.getPosition());
            return ExternalSuggestions.fromLegacy(command, completions);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String stripLeadingSlash(String command) {
        if (command == null) return "";
        return command.startsWith("/") ? command.substring(1) : command;
    }

    @Override
    public Path configDir() {
        File dir = Loader.instance().getConfigDir();
        if (dir == null) dir = new File("config");
        return dir.toPath();
    }
}
