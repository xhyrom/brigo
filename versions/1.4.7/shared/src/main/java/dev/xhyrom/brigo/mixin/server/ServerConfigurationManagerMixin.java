package dev.xhyrom.brigo.mixin.server;

import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.accessor.CommandHandlerExtras;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ServerConfigurationManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft 1.4.7 server sync hooks. 1.4.7 has no PlayerList class and no
 * GameProfile op methods; login goes through {@code playerLoggedIn} and op
 * changes go through addOp/removeOp with a username string.
 */
@Mixin(ServerConfigurationManager.class)
public abstract class ServerConfigurationManagerMixin {
    @Inject(method = "playerLoggedIn", at = @At("RETURN"))
    private void brigo$onPlayerLoggedIn(EntityPlayerMP player, CallbackInfo ci) {
        this.brigo$sendCommands(player);
    }

    @Inject(method = "addOp", at = @At("RETURN"))
    private void brigo$onAddOp(String username, CallbackInfo ci) {
        this.brigo$sendCommandsForUsername(username);
    }

    @Inject(method = "removeOp", at = @At("RETURN"))
    private void brigo$onRemoveOp(String username, CallbackInfo ci) {
        this.brigo$sendCommandsForUsername(username);
    }

    @Unique
    private void brigo$sendCommandsForUsername(String username) {
        if (username == null || username.isEmpty()) return;

        try {
            EntityPlayerMP player = ((ServerConfigurationManager) (Object) this)
                    .getPlayerForUsername(username);
            this.brigo$sendCommands(player);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to send Brigo command tree after permission update", t);
        }
    }

    @Unique
    private void brigo$sendCommands(EntityPlayerMP player) {
        // Offline/fake op entries have no connection; ignore them safely.
        if (player == null || player.playerNetServerHandler == null) return;

        try {
            MinecraftServer server = player.mcServer;
            if (server == null || !(server.getCommandManager() instanceof CommandHandlerExtras)) {
                return;
            }

            ((CommandHandlerExtras) server.getCommandManager()).brigo$sendCommands(player);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to send Brigo command tree on login/permission update", t);
        }
    }
}
