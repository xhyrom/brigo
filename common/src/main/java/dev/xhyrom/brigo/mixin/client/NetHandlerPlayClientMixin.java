package dev.xhyrom.brigo.mixin.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.accessor.NetHandlerPlayClientExtras;
import dev.xhyrom.brigo.client.ClientSuggestionProvider;
import dev.xhyrom.brigo.client.ISuggestionProvider;
import dev.xhyrom.brigo.client.network.CommandsPacket;
import dev.xhyrom.brigo.compat.CompatRegistry;
import dev.xhyrom.brigo.util.SuggestionProviders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.network.play.server.SPacketEntityStatus;
import net.minecraft.network.play.server.SPacketTabComplete;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public class NetHandlerPlayClientMixin implements NetHandlerPlayClientExtras {
    @Shadow private Minecraft client;

    @Unique
    private ClientSuggestionProvider brigo$suggestionsProvider;
    @Unique
    private CommandDispatcher<ISuggestionProvider> brigo$commands = new CommandDispatcher<>();
    @Unique
    private boolean brigo$entityStatusReceived = false;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void onInit(CallbackInfo ci) {
        this.brigo$suggestionsProvider = new ClientSuggestionProvider((NetHandlerPlayClient) (Object) this, client);
    }

    @Inject(method = "handleTabComplete", at = @At("TAIL"))
    private void handleTabComplete(SPacketTabComplete packetIn, CallbackInfo ci) {
        if (this.brigo$suggestionsProvider != null) {
            this.brigo$suggestionsProvider.handleTabComplete(packetIn.getMatches());
        }
    }

    @Inject(method = "handleCustomPayload", at = @At("TAIL"))
    private void handleCustomPayload(SPacketCustomPayload packetIn, CallbackInfo ci) {
        if (!CommandsPacket.COMMANDS_CHANNEL.equals(packetIn.getChannelName())) return;

        if (packetIn.getBufferData() == null) {
            BrigoClient.LOGGER.error("Received an empty Brigo command tree payload");
            return;
        }

        try {
            RootCommandNode<ISuggestionProvider> root = CommandsPacket.read(packetIn.getBufferData());
            this.brigo$commands = new CommandDispatcher<>(root);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to read Brigo command tree from server", t);
        }
    }

    // Register all commands from vanilla server when Brigo is not installed server-side
    @Inject(method = "handleEntityStatus", at = @At("TAIL"))
    private void handleEntityStatus(SPacketEntityStatus packetIn, CallbackInfo ci) {
        if (!this.brigo$commands.getRoot().getChildren().isEmpty() || brigo$entityStatusReceived) return;

        brigo$entityStatusReceived = true;
        brigo$suggestionsProvider().getSuggestionsFromServer().thenAccept(commands -> {
            if (commands == null || !this.brigo$commands.getRoot().getChildren().isEmpty()) return;

            for (Suggestion suggestion : commands.getList()) {
                String text = suggestion.getText();
                if (text == null || text.isEmpty()) continue;

                String name = text.startsWith("/") ? text.substring(1) : text;
                if (name.isEmpty()) continue;

                LiteralCommandNode<ISuggestionProvider> compatCommand =
                        CompatRegistry.createClientCommand(name);

                if (compatCommand != null) {
                    brigo$commands.getRoot().addChild(compatCommand);
                    continue;
                }

                brigo$commands.register(
                        LiteralArgumentBuilder.<ISuggestionProvider>literal(name)
                                .then(
                                        RequiredArgumentBuilder.<ISuggestionProvider, String>argument("params", StringArgumentType.greedyString())
                                                .suggests(SuggestionProviders.ASK_SERVER)
                                )
                );
            }
        });
    }

    @Unique
    @Override
    public ClientSuggestionProvider brigo$suggestionsProvider() {
        return brigo$suggestionsProvider;
    }

    @Unique
    @Override
    public @NotNull CommandDispatcher<ISuggestionProvider> brigo$commands() {
        return brigo$commands;
    }
}
