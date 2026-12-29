package dev.xhyrom.brigo.platform;

import cpw.mods.fml.common.Loader;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.lattice.ExternalSuggestions;
import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommand;
import net.minecraftforge.client.ClientCommandHandler;

import java.io.File;
import java.util.ArrayList;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class ForgePlatform implements Platform {
    @Override
    public String minecraftVersion() {
        return "1.7.10";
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

            Map<?, ?> commands = ClientCommandHandler.instance.getCommands();
            List<String> completions = new ArrayList<>();
            if (input.indexOf(' ') < 0) {
                String lower = input.toLowerCase(Locale.ROOT);
                for (Object key : commands.keySet()) {
                    if (key instanceof String && ((String) key).toLowerCase(Locale.ROOT).startsWith(lower)) {
                        completions.add((String) key);
                    }
                }
            } else {
                Object commandObject = commands.get(input.split(" ", 2)[0]);
                if (commandObject instanceof ICommand) {
                    String[] parts = input.split(" ");
                    String[] args = new String[Math.max(0, parts.length - 1)];
                    System.arraycopy(parts, 1, args, 0, args.length);
                    List<?> matches = ((ICommand) commandObject).addTabCompletionOptions(mc.thePlayer, args);
                    if (matches != null) {
                        for (Object match : matches) {
                            if (match instanceof String) completions.add((String) match);
                        }
                    }
                }
            }
            return completions;
        });
    }

    @Override
    public Path configDir() {
        File dir = Loader.instance().getConfigDir();
        if (dir == null) dir = new File("config");
        return dir.toPath();
    }
}
