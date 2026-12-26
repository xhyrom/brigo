package dev.xhyrom.brigo.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.util.SuggestionProviders;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Converts a server-side command tree for source type {@code S} into a
 * permission-filtered, pure Brigadier client tree.
 */
public class CommandTreeConverter<S> {
    private final Map<CommandNode<S>, CommandNode<ISuggestionProvider>> nodeMapping;
    private final S source;
    private final Map<CommandNode<S>, ArgumentBuilder<ISuggestionProvider, ?>> builders = new HashMap<>();
    private final Map<CommandNode<S>, CommandNode<ISuggestionProvider>> converted = new HashMap<>();
    private final Set<CommandNode<S>> converting = new HashSet<>();
    private RootCommandNode<ISuggestionProvider> clientRoot;

    public CommandTreeConverter(Map<CommandNode<S>, CommandNode<ISuggestionProvider>> nodeMapping,
                                S source) {
        this.nodeMapping = nodeMapping;
        this.source = source;
    }

    public void convertChildren(CommandNode<S> serverRoot,
                                CommandNode<ISuggestionProvider> clientNode) {
        this.clientRoot = clientNode instanceof RootCommandNode
                ? (RootCommandNode<ISuggestionProvider>) clientNode
                : null;

        if (serverRoot instanceof RootCommandNode && clientNode instanceof RootCommandNode) {
            nodeMapping.put(serverRoot, clientNode);
        }

        // Collect every usable node first. This makes redirect resolution independent
        // of hash-map iteration order (e.g. an alias being visited before its target).
        for (CommandNode<S> child : serverRoot.getChildren()) {
            if (child.canUse(source)) {
                collectNode(child);
            }
        }

        for (CommandNode<S> child : serverRoot.getChildren()) {
            if (!child.canUse(source)) continue;

            CommandNode<ISuggestionProvider> convertedChild = buildNode(child);
            if (convertedChild != null) {
                clientNode.addChild(convertedChild);
            }
        }
    }

    private void collectNode(CommandNode<S> serverNode) {
        if (serverNode == null || serverNode instanceof RootCommandNode || builders.containsKey(serverNode)) return;

        builders.put(serverNode, createBuilder(serverNode));

        for (CommandNode<S> child : serverNode.getChildren()) {
            if (child.canUse(source)) {
                collectNode(child);
            }
        }

        CommandNode<S> redirect = serverNode.getRedirect();
        if (redirect != null && redirect.canUse(source)) {
            collectNode(redirect);
        }
    }

    private CommandNode<ISuggestionProvider> buildNode(CommandNode<S> serverNode) {
        if (serverNode == null) return null;
        if (serverNode instanceof RootCommandNode) return this.clientRoot;

        CommandNode<ISuggestionProvider> existing = converted.get(serverNode);
        if (existing != null) return existing;

        if (converting.contains(serverNode)) {
            // A redirect cycle is not representable in a serialized client tree.
            return null;
        }

        ArgumentBuilder<ISuggestionProvider, ?> builder = builders.get(serverNode);
        if (builder == null) {
            collectNode(serverNode);
            builder = builders.get(serverNode);
            if (builder == null) return null;
        }

        converting.add(serverNode);

        CommandNode<S> redirect = serverNode.getRedirect();
        if (redirect != null && redirect.canUse(source)) {
            CommandNode<ISuggestionProvider> convertedRedirect = buildNode(redirect);
            if (convertedRedirect != null) {
                builder.redirect(convertedRedirect);
            }
        }

        CommandNode<ISuggestionProvider> node = builder.build();
        converted.put(serverNode, node);
        nodeMapping.put(serverNode, node);

        for (CommandNode<S> child : serverNode.getChildren()) {
            if (!child.canUse(source)) continue;

            CommandNode<ISuggestionProvider> convertedChild = buildNode(child);
            if (convertedChild != null && !(convertedChild instanceof RootCommandNode)) {
                node.addChild(convertedChild);
            }
        }

        converting.remove(serverNode);
        return node;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentBuilder<ISuggestionProvider, ?> createBuilder(CommandNode<S> serverNode) {
        ArgumentBuilder<ISuggestionProvider, ?> builder =
                (ArgumentBuilder) serverNode.createBuilder();

        builder.requires(client -> true);
        builder.redirect(null);

        if (serverNode.getCommand() != null) {
            builder.executes(context -> 0);
        }

        if (builder instanceof RequiredArgumentBuilder) {
            RequiredArgumentBuilder<ISuggestionProvider, ?> required =
                    (RequiredArgumentBuilder<ISuggestionProvider, ?>) builder;
            ArgumentType<?> type = required.getType();

            if (!ArgumentTypes.isRegistered(type)) {
                // Unknown server argument types degrade to a greedy string with
                // server-provided suggestions, mirroring the wire decoder.
                RequiredArgumentBuilder<ISuggestionProvider, String> replacement =
                        RequiredArgumentBuilder.argument(required.getName(), StringArgumentType.greedyString());
                replacement.requires(client -> true);
                if (serverNode.getCommand() != null) {
                    replacement.executes(context -> 0);
                }
                if (required.getSuggestionsProvider() != null) {
                    replacement.suggests(SuggestionProviders.safelySwap(required.getSuggestionsProvider()));
                } else {
                    replacement.suggests(SuggestionProviders.ASK_SERVER);
                }
                return replacement;
            }

            configureArgumentBuilder(required);
        }

        return builder;
    }

    private void configureArgumentBuilder(RequiredArgumentBuilder<ISuggestionProvider, ?> builder) {
        if (builder.getSuggestionsProvider() != null) {
            builder.suggests(SuggestionProviders.safelySwap(builder.getSuggestionsProvider()));
            return;
        }

        ArgumentType<?> type = builder.getType();
        if (type instanceof StringArgumentType) {
            // Generic strings need the server to provide context-aware suggestions.
            builder.suggests(SuggestionProviders.ASK_SERVER);
        }
        // Other argument types keep their own listSuggestions implementation
        // (built-in booleans and Brigo's typed arguments suggest locally).
    }
}
