package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.lattice.BrigoRuntime;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.relay.PayloadChannel;
import dev.xhyrom.brigo.version.v1_5_2.ClientBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.NetClientHandler;
import net.minecraft.network.packet.Packet1Login;
import net.minecraft.network.packet.Packet203AutoComplete;
import net.minecraft.network.packet.Packet250CustomPayload;
import net.minecraft.network.packet.Packet38EntityStatus;
import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetClientHandler.class)
public class NetClientHandlerMixin {
    @Shadow private Minecraft mc;

    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Ljava/lang/String;I)V", at = @At("RETURN"))
    private void brigo$onInitRemote(Minecraft mc, String host, int port, CallbackInfo ci) {
        this.brigo$initializeRuntime();
    }

    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Ljava/lang/String;ILnet/minecraft/client/gui/GuiScreen;)V", at = @At("RETURN"))
    private void brigo$onInitRemoteWithScreen(Minecraft mc, String host, int port, net.minecraft.client.gui.GuiScreen screen, CallbackInfo ci) {
        this.brigo$initializeRuntime();
    }

    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/server/integrated/IntegratedServer;)V", at = @At("RETURN"))
    private void brigo$onInitIntegrated(Minecraft mc, IntegratedServer server, CallbackInfo ci) {
        this.brigo$initializeRuntime();
    }

    @org.spongepowered.asm.mixin.Unique
    private void brigo$initializeRuntime() {
        try {
            Platform platform = BrigoClient.platform();
            if (platform == null) {
                BrigoClient.LOGGER.warn("Brigo platform is not initialized; skipping runtime setup");
                return;
            }

            ClientBridge bridge = new ClientBridge((NetClientHandler) (Object) this, this.mc);
            // The runtime is a game-lifetime singleton, so re-initialize it for
            // every new connection to drop command trees and pending requests
            // from any previous server.
            BrigoRuntime.init(platform, bridge);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to initialize Brigo runtime for connection", t);
        }
    }

    @Inject(method = "handleLogin", at = @At("RETURN"))
    private void handleLogin(Packet1Login packetIn, CallbackInfo ci) {
        BrigoRuntime.ensureFallbackCommands();
    }

    @Inject(method = "handleAutoComplete", at = @At("TAIL"))
    private void handleAutoComplete(Packet203AutoComplete packetIn, CallbackInfo ci) {
        String text = packetIn.getText();
        if (text == null) return;
        BrigoRuntime.handleTabComplete(text.split("\u0000"));
    }

    @Inject(method = "handleCustomPayload", at = @At("TAIL"))
    private void handleCustomPayload(Packet250CustomPayload packetIn, CallbackInfo ci) {
        if (!PayloadChannel.COMMANDS.equals(packetIn.channel)) return;

        byte[] payload = packetIn.data;
        if (payload == null || payload.length == 0) {
            BrigoClient.LOGGER.error("Received an empty Brigo command tree payload");
            return;
        }

        try {
            BrigoRuntime.handlePayload(payload);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to read Brigo command tree from server", t);
        }
    }

    @Inject(method = "handleEntityStatus", at = @At("TAIL"))
    private void handleEntityStatus(Packet38EntityStatus packetIn, CallbackInfo ci) {
        BrigoRuntime.ensureFallbackCommands();
    }
}
