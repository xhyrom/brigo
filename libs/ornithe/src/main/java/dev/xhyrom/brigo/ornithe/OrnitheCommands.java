package dev.xhyrom.brigo.ornithe;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xhyrom.brigo.lattice.ExternalCommandSuggestions;
import net.ornithemc.osl.commands.api.client.ClientCommands;
import net.ornithemc.osl.commands.api.client.network.handler.ClientPlayNetworkHandlerExtension;
import net.ornithemc.osl.commands.api.command.SharedSuggestionProvider;
import net.ornithemc.osl.commands.api.server.ServerCommands;
import net.ornithemc.osl.commands.api.server.command.CommandSourceBuilder;
import net.ornithemc.osl.commands.api.server.command.CommandSourceStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Compile-time bridge to Ornithe Standard Libraries' Commands API.
 *
 * <p>This module is compiled against OSL and unrelocated Brigadier, then added
 * to Ornithe mod jars after Brigadier relocation. It therefore calls OSL
 * directly while only exchanging Brigadier-free DTOs with the rest of Brigo.</p>
 */
public final class OrnitheCommands {
    private OrnitheCommands() {
    }

    /**
     * Names of client-side commands known to OSL: client-only commands plus
     * the commands in the connection's merged OSL dispatcher.
     */
    public static Collection<String> clientCommandNames(Object connection) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        collectRootLiterals(ClientCommands.dispatcher(), names);
        if (connection instanceof ClientPlayNetworkHandlerExtension) {
            collectRootLiterals(((ClientPlayNetworkHandlerExtension) connection).getCommands(), names);
        }
        return names;
    }

    /**
     * Names of OSL server commands visible to the given player.
     */
    public static Collection<String> serverCommandNames(Object player) {
        CommandDispatcher<CommandSourceStack> dispatcher = ServerCommands.dispatcher();
        if (dispatcher == null) {
            return Collections.emptyList();
        }

        CommandSourceStack source = null;
        if (player instanceof CommandSourceBuilder) {
            source = ((CommandSourceBuilder) player).createCommandSourceStack();
        }

        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (CommandNode<CommandSourceStack> child : dispatcher.getRoot().getChildren()) {
            if (source != null && !child.canUse(source)) {
                continue;
            }
            if (child instanceof LiteralCommandNode) {
                String literal = ((LiteralCommandNode<?>) child).getLiteral();
                if (literal != null && !literal.isEmpty()) {
                    names.add(literal);
                }
            }
        }
        return names;
    }

    /**
     * Requests suggestions from OSL's client and merged command dispatchers.
     * Returns {@code null} when the command is not an OSL command.
     */
    public static CompletableFuture<ExternalCommandSuggestions> clientCommandSuggestions(
            Object connection, String command) {
        if (command == null || !(connection instanceof ClientPlayNetworkHandlerExtension)) {
            return null;
        }

        String root = ExternalCommandSuggestions.rootCommand(command);
        if (root.isEmpty()) {
            return null;
        }

        ClientPlayNetworkHandlerExtension extension = (ClientPlayNetworkHandlerExtension) connection;
        Object rawSource = extension.getSuggestionProvider();
        if (!(rawSource instanceof SharedSuggestionProvider)) {
            return null;
        }
        SharedSuggestionProvider source = (SharedSuggestionProvider) rawSource;

        CommandDispatcher<SharedSuggestionProvider> clientDispatcher =
                asSharedDispatcher(ClientCommands.dispatcher());
        if (clientDispatcher != null && hasRootChild(clientDispatcher, root)) {
            return suggestions(clientDispatcher, source, command).thenApply(OrnitheCommands::convert);
        }

        CommandDispatcher<SharedSuggestionProvider> mergedDispatcher = extension.getCommands();
        if (mergedDispatcher != null && hasRootChild(mergedDispatcher, root)) {
            return suggestions(mergedDispatcher, source, command).thenApply(OrnitheCommands::convert);
        }

        return null;
    }

    private static void collectRootLiterals(CommandDispatcher<?> dispatcher, Set<String> names) {
        if (dispatcher == null) return;

        for (CommandNode<?> child : dispatcher.getRoot().getChildren()) {
            if (!(child instanceof LiteralCommandNode)) continue;
            String literal = ((LiteralCommandNode<?>) child).getLiteral();
            if (literal != null && !literal.isEmpty()) names.add(literal);
        }
    }

    private static boolean hasRootChild(CommandDispatcher<?> dispatcher, String literal) {
        if (dispatcher == null) return false;

        for (CommandNode<?> child : dispatcher.getRoot().getChildren()) {
            if (!(child instanceof LiteralCommandNode)) continue;
            if (literal.equals(((LiteralCommandNode<?>) child).getLiteral())) return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static CommandDispatcher<SharedSuggestionProvider> asSharedDispatcher(CommandDispatcher<?> dispatcher) {
        return (CommandDispatcher<SharedSuggestionProvider>) dispatcher;
    }

    private static <S> CompletableFuture<Suggestions> suggestions(
            CommandDispatcher<S> dispatcher, S source, String command) {
        StringReader reader = new StringReader(command);
        if (reader.canRead() && reader.peek() == '/') {
            reader.skip();
        }
        ParseResults<S> parse = dispatcher.parse(reader, source);
        return dispatcher.getCompletionSuggestions(parse);
    }

    static ExternalCommandSuggestions convert(Suggestions suggestions) {
        if (suggestions == null) {
            return new ExternalCommandSuggestions(0, 0, Collections.emptyList());
        }

        StringRange range = suggestions.getRange();
        List<ExternalCommandSuggestions.Entry> entries = new ArrayList<>();
        for (Suggestion suggestion : suggestions.getList()) {
            StringRange suggestionRange = suggestion.getRange();
            String tooltip = suggestion.getTooltip() == null ? null : suggestion.getTooltip().getString();
            entries.add(new ExternalCommandSuggestions.Entry(
                    suggestionRange.getStart(),
                    suggestionRange.getEnd(),
                    suggestion.getText(),
                    tooltip
            ));
        }
        return new ExternalCommandSuggestions(range.getStart(), range.getEnd(), entries);
    }
}
