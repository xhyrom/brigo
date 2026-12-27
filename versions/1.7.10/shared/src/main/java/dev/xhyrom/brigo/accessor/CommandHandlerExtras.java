package dev.xhyrom.brigo.accessor;

import com.mojang.brigadier.CommandDispatcher;
import dev.xhyrom.brigo.version.v1_7_10.CommandSource;
import net.minecraft.entity.player.EntityPlayerMP;
import org.jetbrains.annotations.NotNull;

public interface CommandHandlerExtras {
    void brigo$sendCommands(@NotNull EntityPlayerMP player);

    CommandDispatcher<CommandSource> brigo$dispatcher();
}
