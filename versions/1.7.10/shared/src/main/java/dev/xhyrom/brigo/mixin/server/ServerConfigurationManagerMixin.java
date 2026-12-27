package dev.xhyrom.brigo.mixin.server;

import com.mojang.authlib.GameProfile;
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
 * Minecraft 1.7.10 server sync hooks. 1.7.10 has no PlayerList class and no
 * sendPlayerPermissionLevel method; the shared Forge/Fabric login hook is
 * {@code playerLoggedIn}, and op changes go through addOp/removeOp.
 */
@Mixin(ServerConfigurationManager.class)
public abstract class ServerConfigurationManagerMixin {
    @Inject(method = "playerLoggedIn", at = @At("RETURN"))
    private void brigo$onPlayerLoggedIn(EntityPlayerMP player, CallbackInfo ci) {
        this.brigo$sendCommands(player);
    }

    @Inject(method = "addOp", at = @At("RETURN"))
    private void brigo$onAddOp(GameProfile profile, CallbackInfo ci) {
        this.brigo$sendCommandsForProfile(profile);
    }

    @Inject(method = "removeOp", at = @At("RETURN"))
    private void brigo$onRemoveOp(GameProfile profile, CallbackInfo ci) {
        this.brigo$sendCommandsForProfile(profile);
    }

    @Unique
    private void brigo$sendCommandsForProfile(GameProfile profile) {
        if (profile == null || profile.getName() == null) return;

        try {
            EntityPlayerMP player = ((ServerConfigurationManager) (Object) this)
                    .getPlayerByUsername(profile.getName());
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
