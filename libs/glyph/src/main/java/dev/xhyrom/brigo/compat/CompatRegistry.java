package dev.xhyrom.brigo.compat;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.CommandTreeConverter;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.util.SuggestionProviders;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Thin facade over the loaded {@link VersionedDefinitions} catalog.
 */
public class CompatRegistry {
    private static final TaggedLogger LOGGER = Logger.tag("brigo");
    private static final Map<String, LiteralCommandNode<ISuggestionProvider>> CLIENT_COMMANDS = new HashMap<>();
    private static volatile VersionedDefinitions definitions;

    public static synchronized void init(String minecraftVersion, Predicate<String> modLoaded) {
        init(VersionedDefinitions.load(minecraftVersion, modLoaded));
    }

    public static synchronized void init(VersionedDefinitions loadedDefinitions) {
        definitions = loadedDefinitions;
        CLIENT_COMMANDS.clear();
    }

    public static VersionedDefinitions getDefinitions() {
        return definitions;
    }

    public static boolean hasCompatFor(Class<?> clazz) {
        if (clazz == null) return false;
        VersionedDefinitions current = definitions;
        return current != null && current.hasCompatForClass(clazz.getName());
    }

    public static <S> LiteralCommandNode<S> getCompatCommand(Class<?> clazz) {
        if (clazz == null) return null;
        VersionedDefinitions current = definitions;
        return current == null ? null : current.getCompatCommandForClass(clazz.getName());
    }

    public static <S> LiteralCommandNode<S> getCompatCommand(String commandLiteral) {
        VersionedDefinitions current = definitions;
        return current == null ? null : current.getCompatCommand(commandLiteral);
    }

    public static <S> LiteralCommandNode<S> getCompatCommandForClass(String className) {
        VersionedDefinitions current = definitions;
        return current == null ? null : current.getCompatCommandForClass(className);
    }

    /**
     * Builds (and caches) a client-side command tree for a known compatibility
     * definition. Used when the server does not run Brigo itself, so vanilla
     * commands still get syntax highlighting and local suggestions.
     */
    public static synchronized LiteralCommandNode<ISuggestionProvider> createClientCommand(String name) {
        if (name == null || name.isEmpty()) return null;

        String key = name.toLowerCase(Locale.ROOT);
        LiteralCommandNode<ISuggestionProvider> cached = CLIENT_COMMANDS.get(key);
        if (cached != null) return cached;

        VersionedDefinitions current = definitions;
        LiteralCommandNode<ISuggestionProvider> compat =
                current == null ? null : current.getCompatCommand(key);
        if (compat == null) return null;

        try {
            RootCommandNode<ISuggestionProvider> serverRoot = new RootCommandNode<>();
            serverRoot.addChild(compat);

            RootCommandNode<ISuggestionProvider> clientRoot = new RootCommandNode<>();
            new CommandTreeConverter<ISuggestionProvider>(new HashMap<>(), null)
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
            LOGGER.error("Failed to build client compatibility command {}", name, t);
            return null;
        }
    }

    /**
     * Builds a local client command node for a command discovered at runtime:
     * known commands reuse their compatibility definition, everything else
     * gets the generic greedy parameter routed to server suggestions.
     */
    public static LiteralCommandNode<ISuggestionProvider> createClientCommandOrFallback(String name) {
        if (name == null || name.isEmpty()) return null;

        LiteralCommandNode<ISuggestionProvider> compat = createClientCommand(name);
        if (compat != null) return compat;

        return LiteralArgumentBuilder.<ISuggestionProvider>literal(name)
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument("params",
                        StringArgumentType.greedyString())
                        .suggests(SuggestionProviders.askServer()))
                .build();
    }
}
