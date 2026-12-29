package dev.xhyrom.brigo.version.v1_6_4;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.command.CommandTreeConverter;
import dev.xhyrom.brigo.compat.CompatRegistry;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.compat.VersionedDefinitions;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.util.SuggestionProviders;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Minecraft 1.6.4 server-side command tree bridge. Registers each vanilla or
 * modded {@link ICommand} into a Brigadier dispatcher, resolving its command
 * definition by command name from the versioned catalog and falling back to a
 * generic greedy server-suggestion argument. Permission predicates and alias
 * redirects are applied before converting the tree for a player and sending
 * the relay payload.
 */
public final class ServerBridge {
    private final VersionedDefinitions definitions;
    private final CommandDispatcher<CommandSource> dispatcher = new CommandDispatcher<>();

    public ServerBridge() {
        ArgumentTypes.init();

        Platform platform = BrigoClient.platform();
        String minecraftVersion = platform != null ? platform.minecraftVersion() : "1.6.4";
        Predicate<String> modLoaded = platform != null ? platform::isModLoaded : modId -> false;
        this.definitions = VersionedDefinitions.load(minecraftVersion, modLoaded);
    }

    public ServerBridge(VersionedDefinitions definitions) {
        ArgumentTypes.init();
        this.definitions = definitions;
    }

    public CommandDispatcher<CommandSource> dispatcher() {
        return this.dispatcher;
    }

    public VersionedDefinitions definitions() {
        return this.definitions;
    }

    /**
     * Mirrors one Minecraft command registration into the Brigo dispatcher.
     */
    public void registerCommand(ICommand command) {
        if (command == null) return;

        Predicate<CommandSource> requirement = source -> {
            try {
                ICommandSender sender = source == null ? null : source.getSender();
                if (sender == null) return false;
                // 1.6.4 ICommand exposes canCommandSenderUseCommand(sender)
                // instead of the per-server permission check used by 1.9+.
                return command.canCommandSenderUseCommand(sender);
            } catch (Throwable t) {
                return false;
            }
        };

        LiteralCommandNode<CommandSource> node;
        LiteralCommandNode<CommandSource> compatNode =
                this.definitions.getCompatCommand(command.getCommandName());
        if (compatNode == null) {
            // Keep generic class-name compatibility for definitions whose
            // literal differs from the Minecraft command name.
            compatNode = this.definitions.getCompatCommandForClass(command.getClass().getName());
        }

        if (compatNode != null) {
            LiteralArgumentBuilder<CommandSource> builder =
                    LiteralArgumentBuilder.<CommandSource>literal(compatNode.getLiteral())
                            .requires(requirement);

            if (compatNode.getCommand() != null) {
                builder.executes(compatNode.getCommand());
            }

            if (compatNode.getRedirect() != null) {
                builder.redirect(compatNode.getRedirect());
            }

            for (CommandNode<CommandSource> child : compatNode.getChildren()) {
                builder.then(child);
            }

            node = builder.build();
        } else {
            node = LiteralArgumentBuilder.<CommandSource>literal(command.getCommandName())
                    .requires(requirement)
                    .then(createParameterArgument())
                    .build();
        }

        this.dispatcher.getRoot().addChild(node);

        @SuppressWarnings("unchecked")
        List<String> aliases = command.getCommandAliases();
        if (aliases == null) return;

        for (String alias : aliases) {
            if (alias == null || alias.isEmpty() || alias.equals(command.getCommandName())) continue;

            this.dispatcher.register(
                    LiteralArgumentBuilder.<CommandSource>literal(alias)
                            .requires(requirement)
                            .redirect(node)
            );
        }
    }

    private static RequiredArgumentBuilder<CommandSource, String> createParameterArgument() {
        return RequiredArgumentBuilder.<CommandSource, String>argument("params", StringArgumentType.greedyString())
                .suggests(SuggestionProviders.askServer());
    }

    /**
     * Resends the command tree to every connected player after a command is
     * registered. During server bootstrap the player list may not be ready.
     */
    public void resendCommands(MinecraftServer server) {
        try {
            if (server == null) return;

            ServerConfigurationManager playerList = server.getConfigurationManager();
            if (playerList == null) return;

            // 1.6.4 exposes the player list as a public field.
            List<?> players = playerList.playerEntityList;
            if (players == null) return;

            for (Object candidate : players) {
                if (candidate instanceof EntityPlayerMP) {
                    sendCommands((EntityPlayerMP) candidate);
                }
            }
        } catch (Throwable t) {
            // The player list is not ready yet during server bootstrap.
            BrigoClient.LOGGER.debug("Could not resend command tree after command registration", t);
        }
    }

    /**
     * Sends the permission-filtered command tree to one player. Offline or
     * otherwise connectionless players (for example fake op entries) are
     * ignored safely.
     */
    public void sendCommands(EntityPlayerMP player) {
        if (player == null || player.playerNetServerHandler == null) return;

        try {
            CommandSource source = CommandSource.adapt(player);
            RootCommandNode<ISuggestionProvider> clientRoot = buildClientCommandTree(source);

            player.playerNetServerHandler.sendPacketToPlayer(ClientBridge.encodeCommandsPayload(clientRoot));
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to send Brigo command tree to player {}", player.getCommandSenderName(), t);
        }
    }

    public RootCommandNode<ISuggestionProvider> buildClientCommandTree(CommandSource source) {
        Map<CommandNode<CommandSource>, CommandNode<ISuggestionProvider>> nodeMapping = new HashMap<>();
        RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();

        nodeMapping.put(this.dispatcher.getRoot(), clientRoot);

        new CommandTreeConverter<CommandSource>(nodeMapping, source)
                .convertChildren(this.dispatcher.getRoot(), clientRoot);

        addExternalCommands(clientRoot, source);

        return clientRoot;
    }

    private void addExternalCommands(RootCommandNode<ISuggestionProvider> clientRoot, CommandSource source) {
        Platform platform = BrigoClient.platform();
        if (platform == null || source == null) return;

        ICommandSender sender = source.getSender();
        if (sender == null) return;

        Collection<String> names;
        try {
            names = platform.serverCommandNames(sender);
        } catch (Throwable t) {
            BrigoClient.LOGGER.debug("Failed to read external server commands", t);
            return;
        }

        for (String name : names) {
            if (name == null) continue;
            String literal = name.startsWith("/") ? name.substring(1) : name;
            if (literal.isEmpty() || clientRoot.getChild(literal) != null) continue;

            LiteralCommandNode<ISuggestionProvider> node =
                    CompatRegistry.createClientCommandOrFallback(literal);
            if (node != null) clientRoot.addChild(node);
        }
    }
}
