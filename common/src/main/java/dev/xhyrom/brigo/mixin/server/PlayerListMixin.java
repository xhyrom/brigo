package dev.xhyrom.brigo.mixin.server;

import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.accessor.CommandHandlerExtras;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
    @Shadow @Final private MinecraftServer server;

    @Inject(method = "sendPlayerPermissionLevel", at = @At("HEAD"))
    public void sendPlayerPermissionLevel(EntityPlayerMP player, int permLevel, CallbackInfo ci) {
        // addOp calls sendPlayerPermissionLevel with null for offline players.
        // Sending the command tree is pointless in that case and previously caused
        // a NullPointerException on startup (e.g. when PlaneFix adds a fake op).
        if (player == null || player.connection == null) return;

        try {
            if (this.server == null || !(this.server.getCommandManager() instanceof CommandHandlerExtras)) {
                return;
            }

            ((CommandHandlerExtras) this.server.getCommandManager()).brigo$sendCommands(player);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to send Brigo command tree on permission update", t);
        }
    }
}
