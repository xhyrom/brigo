package dev.xhyrom.brigo.version.v1_10_2;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

/**
 * Server-side command source used as the {@code CommandTreeConverter} source
 * type. Suggestions stay server-authoritative; the server only builds and
 * filters the tree for each player.
 */
public final class CommandSource implements ISuggestionProvider {
    private final ICommandSender sender;

    private CommandSource(ICommandSender sender) {
        this.sender = sender;
    }

    public static CommandSource adapt(final ICommandSender sender) {
        return new CommandSource(sender);
    }

    public ICommandSender getSender() {
        return this.sender;
    }

    @Override
    public Collection<String> getPlayerNames() {
        try {
            MinecraftServer server = this.sender == null ? null : this.sender.getServer();
            String[] names = server == null ? null : server.getOnlinePlayerNames();
            return names == null ? Collections.<String>emptyList() : Arrays.asList(names);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }

    @Override
    public CompletableFuture<Suggestions> getSuggestionsFromServer(
            CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
        return suggestionsBuilder.buildFuture();
    }

    @Override
    public CompletableFuture<Suggestions> getSuggestionsFromServer() {
        return Suggestions.empty();
    }
}
