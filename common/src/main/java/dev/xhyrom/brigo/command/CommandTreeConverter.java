package dev.xhyrom.brigo.command;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.client.ISuggestionProvider;
import dev.xhyrom.brigo.util.SuggestionProviders;

import java.util.Map;
import java.util.Set;

public class CommandTreeConverter {
    private final Map<CommandNode<CommandSource>, CommandNode<ISuggestionProvider>> nodeMapping;
    private final CommandSource source;
    private final Map<CommandNode<CommandSource>, ArgumentBuilder<ISuggestionProvider, ?>> builders = Maps.newHashMap();
    private final Map<CommandNode<CommandSource>, CommandNode<ISuggestionProvider>> converted = Maps.newHashMap();
    private final Set<CommandNode<CommandSource>> converting = Sets.newHashSet();
    private RootCommandNode<ISuggestionProvider> clientRoot;

    public CommandTreeConverter(Map<CommandNode<CommandSource>, CommandNode<ISuggestionProvider>> nodeMapping,
                         CommandSource source) {
        this.nodeMapping = nodeMapping;
        this.source = source;
    }

    public void convertChildren(CommandNode<CommandSource> serverRoot,
                                CommandNode<ISuggestionProvider> clientNode) {
        this.clientRoot = clientNode instanceof RootCommandNode
                ? (RootCommandNode<ISuggestionProvider>) clientNode
                : null;

        if (serverRoot instanceof RootCommandNode && clientNode instanceof RootCommandNode) {
            nodeMapping.put(serverRoot, clientNode);
        }

        // Collect every usable node first. This makes redirect resolution independent
        // of hash-map iteration order (e.g. an alias being visited before its target).
        for (CommandNode<CommandSource> child : serverRoot.getChildren()) {
            if (child.canUse(source)) {
                collectNode(child);
            }
        }

        for (CommandNode<CommandSource> child : serverRoot.getChildren()) {
            if (!child.canUse(source)) continue;

            CommandNode<ISuggestionProvider> convertedChild = buildNode(child);
            if (convertedChild != null) {
                clientNode.addChild(convertedChild);
            }
        }
    }

    private void collectNode(CommandNode<CommandSource> serverNode) {
        if (serverNode == null || serverNode instanceof RootCommandNode || builders.containsKey(serverNode)) return;

        builders.put(serverNode, createBuilder(serverNode));

        for (CommandNode<CommandSource> child : serverNode.getChildren()) {
            if (child.canUse(source)) {
                collectNode(child);
            }
        }

        CommandNode<CommandSource> redirect = serverNode.getRedirect();
        if (redirect != null && redirect.canUse(source)) {
            collectNode(redirect);
        }
    }

    private CommandNode<ISuggestionProvider> buildNode(CommandNode<CommandSource> serverNode) {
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

        CommandNode<CommandSource> redirect = serverNode.getRedirect();
        if (redirect != null && redirect.canUse(source)) {
            CommandNode<ISuggestionProvider> convertedRedirect = buildNode(redirect);
            if (convertedRedirect != null) {
                builder.redirect(convertedRedirect);
            }
        }

        CommandNode<ISuggestionProvider> node = builder.build();
        converted.put(serverNode, node);
        nodeMapping.put(serverNode, node);

        for (CommandNode<CommandSource> child : serverNode.getChildren()) {
            if (!child.canUse(source)) continue;

            CommandNode<ISuggestionProvider> convertedChild = buildNode(child);
            if (convertedChild != null && !(convertedChild instanceof RootCommandNode)) {
                node.addChild(convertedChild);
            }
        }

        converting.remove(serverNode);
        return node;
    }

    @SuppressWarnings("unchecked")
    private ArgumentBuilder<ISuggestionProvider, ?> createBuilder(CommandNode<CommandSource> serverNode) {
        ArgumentBuilder<ISuggestionProvider, ?> builder =
                (ArgumentBuilder) serverNode.createBuilder();

        builder.requires(client -> true);
        builder.redirect(null);

        if (serverNode.getCommand() != null) {
            builder.executes(context -> 0);
        }

        if (builder instanceof RequiredArgumentBuilder) {
            configureArgumentBuilder((RequiredArgumentBuilder<ISuggestionProvider, ?>) builder);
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
