package dev.xhyrom.brigo.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.client.ISuggestionProvider;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

public class CommandSource implements ISuggestionProvider {
    private final ICommandSender sender;

    public CommandSource(ICommandSender sender) {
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
        MinecraftServer server = this.sender == null ? null : this.sender.getServer();
        String[] names = server == null ? null : server.getOnlinePlayerNames();
        return names == null ? Collections.emptyList() : Arrays.asList(names);
    }

    @Override
    public CompletableFuture<Suggestions> getSuggestionsFromServer(CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
        return suggestionsBuilder.buildFuture();
    }

    @Override
    public CompletableFuture<Suggestions> getSuggestionsFromServer() {
        return Suggestions.empty();
    }
}
