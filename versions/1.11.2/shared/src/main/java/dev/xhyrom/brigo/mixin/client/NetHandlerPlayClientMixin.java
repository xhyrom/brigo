package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.lattice.BrigoRuntime;
import dev.xhyrom.brigo.lattice.Platform;
import dev.xhyrom.brigo.relay.PayloadChannel;
import dev.xhyrom.brigo.version.v1_11_2.ClientBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.network.play.server.SPacketEntityStatus;
import net.minecraft.network.play.server.SPacketJoinGame;
import net.minecraft.network.play.server.SPacketTabComplete;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public class NetHandlerPlayClientMixin {
    // MCP 1.11.2 names this field gameController (1.12.2 calls it client).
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

    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void handleJoinGame(SPacketJoinGame packetIn, CallbackInfo ci) {
        BrigoRuntime.ensureFallbackCommands();
    }

    @Inject(method = "handleTabComplete", at = @At("TAIL"))
    private void handleTabComplete(SPacketTabComplete packetIn, CallbackInfo ci) {
        BrigoRuntime.handleTabComplete(packetIn.getMatches());
    }

    @Inject(method = "handleCustomPayload", at = @At("TAIL"))
    private void handleCustomPayload(SPacketCustomPayload packetIn, CallbackInfo ci) {
        if (!PayloadChannel.COMMANDS.equals(packetIn.getChannelName())) return;

        PacketBuffer buffer = packetIn.getBufferData();
        if (buffer == null) {
            BrigoClient.LOGGER.error("Received an empty Brigo command tree payload");
            return;
        }

        try {
            byte[] payload = new byte[buffer.readableBytes()];
            buffer.getBytes(buffer.readerIndex(), payload);
            BrigoRuntime.handlePayload(payload);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to read Brigo command tree from server", t);
        }
    }

    // Register all commands from vanilla server when Brigo is not installed server-side
    @Inject(method = "handleEntityStatus", at = @At("TAIL"))
    private void handleEntityStatus(SPacketEntityStatus packetIn, CallbackInfo ci) {
        BrigoRuntime.ensureFallbackCommands();
    }
}
