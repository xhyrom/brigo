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
 * Minecraft 1.6.4 server sync hooks. 1.6.4 has no PlayerList class and no
 * sendPlayerPermissionLevel method; the shared Forge/Fabric login hook is
 * {@code playerLoggedIn}, and op changes go through addOp/removeOp with a
 * player name.
 */
@Mixin(ServerConfigurationManager.class)
public abstract class ServerConfigurationManagerMixin {
    @Inject(method = "playerLoggedIn", at = @At("RETURN"))
    private void brigo$onPlayerLoggedIn(EntityPlayerMP player, CallbackInfo ci) {
        this.brigo$sendCommands(player);
    }

    @Inject(method = "addOp", at = @At("RETURN"))
    private void brigo$onAddOp(String name, CallbackInfo ci) {
        this.brigo$sendCommandsForName(name);
    }

    @Inject(method = "removeOp", at = @At("RETURN"))
    private void brigo$onRemoveOp(String name, CallbackInfo ci) {
        this.brigo$sendCommandsForName(name);
    }

    @Unique
    private void brigo$sendCommandsForName(String name) {
        if (name == null || name.isEmpty()) return;

        try {
            EntityPlayerMP player = ((ServerConfigurationManager) (Object) this)
                    .getPlayerForUsername(name);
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
