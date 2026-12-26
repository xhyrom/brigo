package dev.xhyrom.brigo.compat;

import com.google.common.collect.Maps;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.BrigoClient;
import dev.xhyrom.brigo.client.ISuggestionProvider;
import dev.xhyrom.brigo.command.CommandSource;
import dev.xhyrom.brigo.command.CommandTreeConverter;
import dev.xhyrom.brigo.command.serialization.BrigoArgumentTypeParser;
import dev.xhyrom.brigo.compat.mods.*;
import dev.xhyrom.brigo.platform.Services;
import me.lucko.commodore.file.BrigadierArgumentTypeParser;
import me.lucko.commodore.file.CommodoreFileReader;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public class CompatRegistry {
    private static final Map<String, LiteralCommandNode<CommandSource>> REGISTERED_COMMANDS = Maps.newHashMap();
    private static final Map<String, LiteralCommandNode<CommandSource>> COMMANDS_BY_NAME = Maps.newHashMap();
    private static final Map<String, LiteralCommandNode<ISuggestionProvider>> CLIENT_COMMANDS = Maps.newHashMap();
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

    /**
     * Builds (and caches) a client-side command tree for a known compatibility
     * definition. Used when the server does not run Brigo itself, so vanilla
     * commands still get syntax highlighting and local suggestions.
     */
    @Nullable
    public static synchronized LiteralCommandNode<ISuggestionProvider> createClientCommand(@Nullable String name) {
        if (name == null || name.isEmpty()) return null;

        String key = name.toLowerCase(Locale.ROOT);
        LiteralCommandNode<ISuggestionProvider> cached = CLIENT_COMMANDS.get(key);
        if (cached != null) return cached;

        LiteralCommandNode<CommandSource> compat = COMMANDS_BY_NAME.get(key);
        if (compat == null) return null;

        try {
            RootCommandNode<CommandSource> serverRoot = new RootCommandNode<>();
            serverRoot.addChild(compat);

            RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();
            new CommandTreeConverter(Maps.newHashMap(), CommandSource.adapt(null))
                    .convertChildren(serverRoot, clientRoot);

            CommandNode<ISuggestionProvider> converted = clientRoot.getChild(compat.getLiteral());
            if (!(converted instanceof LiteralCommandNode)) return null;

            LiteralCommandNode<ISuggestionProvider> result;
            if (compat.getLiteral().equals(name)) {
                result = (LiteralCommandNode<ISuggestionProvider>) converted;
            } else {
                LiteralArgumentBuilder<ISuggestionProvider> builder = LiteralArgumentBuilder.literal(name);
                if (converted.getCommand() != null) {
                    builder.executes(converted.getCommand());
                }
                for (CommandNode<ISuggestionProvider> child : converted.getChildren()) {
                    builder.then(child);
                }
                result = builder.build();
            }

            CLIENT_COMMANDS.put(key, result);
            return result;
        } catch (Throwable t) {
            BrigoClient.LOGGER.error("Failed to build client compatibility command {}", name, t);
            return null;
        }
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
                COMMANDS_BY_NAME.put(command.getLiteral().toLowerCase(Locale.ROOT), command);

                Map<String, Collection<String>> modAliases = mod.aliases();
                Collection<String> aliases = modAliases == null ? null : modAliases.get(clazz);
                if (aliases != null) {
                    for (String alias : aliases) {
                        if (alias != null && !alias.isEmpty()) {
                            COMMANDS_BY_NAME.put(alias.toLowerCase(Locale.ROOT), command);
                        }
                    }
                }

                BrigoClient.LOGGER.debug("Registered compatibility command: {}", clazz);
            } catch (Exception e) {
                BrigoClient.LOGGER.error("Failed to load compatibility for {} in mod {}", clazz, mod.identifier(), e);
            }
        });
    }
}
