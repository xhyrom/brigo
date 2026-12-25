package dev.xhyrom.brigo.compat;

import com.google.common.collect.Maps;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.command.CommandSource;
import dev.xhyrom.brigo.command.serialization.BrigoArgumentTypeParser;
import dev.xhyrom.brigo.compat.mods.*;
import dev.xhyrom.brigo.platform.Services;
import me.lucko.commodore.file.BrigadierArgumentTypeParser;
import me.lucko.commodore.file.CommodoreFileReader;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.util.Map;
import java.util.function.Supplier;

public class CompatRegistry {
    private static final Map<String, LiteralCommandNode<CommandSource>> REGISTERED_COMMANDS = Maps.newHashMap();
    private static final CommodoreFileReader COMMAND_READER = CommodoreFileReader.builder()
            .withArgumentTypeParser(BrigadierArgumentTypeParser.INSTANCE)
            .withArgumentTypeParser(BrigoArgumentTypeParser.INSTANCE)
            .build();

    public static void init() {
        register("minecraft", MinecraftMod::new);
        register("baubles", BaublesMod::new);
        register("thaumcraft", ThaumcraftMod::new);
    }

    public static boolean hasCompatFor(Class<?> clazz) {
        return REGISTERED_COMMANDS.containsKey(clazz.getName());
    }

    public static LiteralCommandNode<CommandSource> getCompatCommand(Class<?> clazz) {
        return REGISTERED_COMMANDS.get(clazz.getName());
    }

    private static InputStream getResource(final String path) {
        return CompatRegistry.class.getResourceAsStream("/assets/brigo/commands/" + path);
    }

    private static void register(final @NotNull String modId, final @NotNull Supplier<CompatMod> lazyMod) {
        // "minecraft" is not reported as a loaded mod by every loader (notably Forge),
        // but its commands are always present and its compatibility data is always safe to load.
        if (!"minecraft".equals(modId) && !Services.AGNOS.isModLoaded(modId)) return;

        BrigoClient.LOGGER.info("Loading compatibility for mod: {}", modId);

        CompatMod mod = lazyMod.get();
        if (mod.commands() == null) return;

        mod.commands().forEach(clazz -> {
            String path = mod.identifier() + "/" + clazz + ".commodore";
            InputStream stream = getResource(path);

            if (stream == null) {
                BrigoClient.LOGGER.warn("Missing compatibility definition: {}", path);
                return;
            }

            try {
                LiteralCommandNode<CommandSource> command =
                        COMMAND_READER.parse(stream);

                if (command == null) {
                    BrigoClient.LOGGER.warn("Empty compatibility definition: {}", path);
                    return;
                }

                REGISTERED_COMMANDS.put(clazz, command);
                BrigoClient.LOGGER.debug("Registered compatibility command: {}", clazz);
            } catch (Exception e) {
                BrigoClient.LOGGER.error("Failed to load compatibility for {} in mod {}", clazz, mod.identifier(), e);
            }
        });
    }
}
