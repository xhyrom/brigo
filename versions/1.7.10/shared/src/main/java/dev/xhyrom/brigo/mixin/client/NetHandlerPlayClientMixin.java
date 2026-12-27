package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.lattice.BrigoRuntime;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.relay.PayloadChannel;
import dev.xhyrom.brigo.version.v1_7_10.ClientBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S3APacketTabComplete;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public class NetHandlerPlayClientMixin {
    // MCP 1.7.10 names this field gameController.
    @Shadow private Minecraft gameController;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void onInit(CallbackInfo ci) {
        try {
            Platform platform = BrigoClient.platform();
            if (platform == null) {
                BrigoClient.LOGGER.warn("Brigo platform is not initialized; skipping runtime setup");
                return;
            }

            ClientBridge bridge = new ClientBridge((NetHandlerPlayClient) (Object) this, this.gameController);
            // The runtime is a game-lifetime singleton, so re-initialize it for
            // every new connection to drop command trees and pending requests
            // from any previous server.
            BrigoRuntime.init(platform, bridge);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to initialize Brigo runtime for connection", t);
        }
    }

    // Vanilla 1.7.10 never sends the 1.9+ login entity status packets, so
    // request the server command list as soon as the player joins.
    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void handleJoinGame(S01PacketJoinGame packetIn, CallbackInfo ci) {
        BrigoRuntime.ensureFallbackCommands();
    }

    @Inject(method = "handleTabComplete", at = @At("TAIL"))
    private void handleTabComplete(S3APacketTabComplete packetIn, CallbackInfo ci) {
        BrigoRuntime.handleTabComplete(packetIn.func_149630_c());
    }

    @Inject(method = "handleCustomPayload", at = @At("TAIL"))
    private void handleCustomPayload(S3FPacketCustomPayload packetIn, CallbackInfo ci) {
        if (!PayloadChannel.COMMANDS.equals(packetIn.func_149169_c())) return;

        byte[] payload = packetIn.func_149168_d();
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

    // Register all commands from vanilla server when Brigo is not installed server-side
    @Inject(method = "handleEntityStatus", at = @At("TAIL"))
    private void handleEntityStatus(S19PacketEntityStatus packetIn, CallbackInfo ci) {
        BrigoRuntime.ensureFallbackCommands();
    }
}
