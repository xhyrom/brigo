package dev.xhyrom.brigo.mixin.server;

import com.google.common.collect.Maps;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.accessor.CommandHandlerExtras;
import dev.xhyrom.brigo.client.ISuggestionProvider;
import dev.xhyrom.brigo.client.network.CommandsPacket;
import dev.xhyrom.brigo.command.CommandSource;
import dev.xhyrom.brigo.command.CommandTreeConverter;
import dev.xhyrom.brigo.compat.CompatRegistry;
import dev.xhyrom.brigo.util.SuggestionProviders;
import net.minecraft.command.CommandHandler;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerList;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.function.Predicate;

@Mixin(CommandHandler.class)
public abstract class CommandHandlerMixin implements CommandHandlerExtras {
    @Shadow
    protected abstract MinecraftServer getServer();

    @Unique
    private final CommandDispatcher<CommandSource> brigo$dispatcher = new CommandDispatcher<>();

    @Inject(method = "registerCommand", at = @At("HEAD"))
    private void onRegisterCommand(ICommand command, CallbackInfoReturnable<ICommand> cir) {
        try {
            brigo$registerBrigoCommand(command);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to register Brigo compatibility for command {}", command.getName(), t);
        }

        brigo$resendCommands();
    }

    @Unique
    private void brigo$registerBrigoCommand(ICommand command) {
        Predicate<CommandSource> requirement = source -> {
            try {
                ICommandSender sender = source.getSender();
                if (sender == null) return false;
                MinecraftServer server = sender.getServer();
                return server == null || command.checkPermission(server, sender);
            } catch (Throwable t) {
                return false;
            }
        };

        final LiteralCommandNode<CommandSource> node;
        if (CompatRegistry.hasCompatFor(command.getClass())) {
            LiteralCommandNode<CommandSource> compatNode = CompatRegistry.getCompatCommand(command.getClass());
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
            node = LiteralArgumentBuilder.<CommandSource>literal(command.getName())
                    .requires(requirement)
                    .then(brigo$createParameterArgument())
                    .build();
        }

        brigo$dispatcher.getRoot().addChild(node);

        java.util.List<String> aliases = command.getAliases();
        if (aliases == null) return;

        for (String alias : aliases) {
            if (alias == null || alias.isEmpty() || alias.equals(command.getName())) continue;

            brigo$dispatcher.register(
                    LiteralArgumentBuilder.<CommandSource>literal(alias)
                            .requires(requirement)
                            .redirect(node)
            );
        }
    }

    @Unique
    private RequiredArgumentBuilder<CommandSource, String> brigo$createParameterArgument() {
        return RequiredArgumentBuilder.<CommandSource, String>argument("params", StringArgumentType.greedyString())
                .suggests(SuggestionProviders.askServer());
    }

    @Unique
    private void brigo$resendCommands() {
        try {
            MinecraftServer server = getServer();
            if (server == null) return;

            PlayerList playerList = server.getPlayerList();
            if (playerList == null) return;

            for (Object player : playerList.getPlayers()) {
                if (player instanceof EntityPlayerMP) {
                    brigo$sendCommands((EntityPlayerMP) player);
                }
            }
        } catch (Throwable t) {
            // The player list is not ready yet during server bootstrap.
            BrigoClient.LOGGER.debug("Could not resend command tree after command registration", t);
        }
    }

    @Unique
    @Override
    public void brigo$sendCommands(@NotNull EntityPlayerMP player) {
        if (player.connection == null) return;

        try {
            CommandSource source = CommandSource.adapt(player);
            RootCommandNode<ISuggestionProvider> clientRoot = brigo$buildClientCommandTree(source);

            player.connection.sendPacket(CommandsPacket.create(clientRoot));
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to send Brigo command tree to player {}", player.getName(), t);
        }
    }

    @Unique
    private RootCommandNode<ISuggestionProvider> brigo$buildClientCommandTree(CommandSource source) {
        Map<CommandNode<CommandSource>, CommandNode<ISuggestionProvider>> nodeMapping = Maps.newHashMap();
        RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();

        nodeMapping.put(brigo$dispatcher.getRoot(), clientRoot);

        new CommandTreeConverter(nodeMapping, source)
                .convertChildren(brigo$dispatcher.getRoot(), clientRoot);

        return clientRoot;
    }

    @Unique
    @Override
    public CommandDispatcher<CommandSource> brigo$dispatcher() {
        return brigo$dispatcher;
    }
}
