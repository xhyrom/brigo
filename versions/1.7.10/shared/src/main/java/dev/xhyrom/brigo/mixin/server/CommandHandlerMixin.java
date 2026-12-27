package dev.xhyrom.brigo.mixin.server;

import com.mojang.brigadier.CommandDispatcher;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.accessor.CommandHandlerExtras;
import dev.xhyrom.brigo.version.v1_7_10.CommandSource;
import dev.xhyrom.brigo.version.v1_7_10.ServerBridge;
import net.minecraft.command.CommandHandler;
import net.minecraft.command.ICommand;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CommandHandler.class)
public abstract class CommandHandlerMixin implements CommandHandlerExtras {
    @Unique
    private ServerBridge brigo$serverBridge;

    @Unique
    private ServerBridge brigo$serverBridge() {
        if (this.brigo$serverBridge == null) {
            this.brigo$serverBridge = new ServerBridge();
        }
        return this.brigo$serverBridge;
    }

    @Inject(method = "registerCommand", at = @At("HEAD"))
    private void onRegisterCommand(ICommand command, CallbackInfoReturnable<ICommand> cir) {
        ServerBridge bridge = null;
        try {
            bridge = brigo$serverBridge();
            bridge.registerCommand(command);
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to register Brigo compatibility for command {}", command.getCommandName(), t);
        }

        if (bridge != null) {
            try {
                // 1.7.10 CommandHandler has no server reference; the static
                // MinecraftServer accessor is shared by Forge and Fabric.
                bridge.resendCommands(MinecraftServer.getServer());
            } catch (Throwable t) {
                BrigoClient.LOGGER.error("Failed to resend Brigo command tree after command {}", command.getCommandName(), t);
            }
        }
    }

    @Unique
    @Override
    public void brigo$sendCommands(@NotNull EntityPlayerMP player) {
        brigo$serverBridge().sendCommands(player);
    }

    @Unique
    @Override
    public CommandDispatcher<CommandSource> brigo$dispatcher() {
        return brigo$serverBridge().dispatcher();
    }
}
