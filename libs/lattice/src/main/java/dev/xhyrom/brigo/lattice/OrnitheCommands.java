package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Optional bridge to Ornithe Standard Libraries' Commands API
 * ({@code osl-commands}). OSL keeps its own Brigadier dispatchers for client
 * and server commands instead of registering them with vanilla's command
 * manager, so Brigo has to read the command names from those dispatchers
 * directly.
 *
 * <p>The OSL jars are not on Brigo's compile classpath and only exist on
 * Ornithe installs, therefore every interaction is reflective and degrades to
 * an empty result when OSL Commands is absent.</p>
 */
public final class OrnitheCommands {
    private static final Class<?> SERVER_COMMANDS = findClass(
            "net.ornithemc.osl.commands.api.server.ServerCommands");
    private static final Class<?> CLIENT_COMMANDS = findClass(
            "net.ornithemc.osl.commands.api.client.ClientCommands");
    private static final Class<?> BRIGADIER_COMMANDS = findClass(
            "net.ornithemc.osl.commands.impl.BrigadierCommandsImpl");

    private OrnitheCommands() {
    }

    /**
     * Names of commands known to OSL on the client: the connection's merged
     * dispatcher (server commands sent by OSL plus OSL client commands) and
     * the client-only dispatcher.
     */
    public static Collection<String> clientCommandNames(Object connection) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        if (connection != null) {
            collectRootLiterals(invokeNoArg(connection, "getCommands"), null, names);
        }
        collectRootLiterals(staticDispatcher(CLIENT_COMMANDS), null, names);
        return names;
    }

    /**
     * Names of OSL server commands the given player is allowed to use. When
     * OSL is absent or the dispatcher is not initialized yet this returns an
     * empty collection.
     */
    public static Collection<String> serverCommandNames(Object player) {
        Object dispatcher = staticDispatcher(SERVER_COMMANDS);
        if (dispatcher == null) {
            return Collections.emptyList();
        }

        // OSL injects createCommandSourceStack() onto entities; if the player
        // does not expose it we still include the commands and let the server
        // enforce permissions when one is executed.
        Object source = player == null ? null : invokeNoArg(player, "createCommandSourceStack");
        LinkedHashSet<String> names = new LinkedHashSet<>();
        collectRootLiterals(dispatcher, source, names);
        return names;
    }

    /**
     * Requests suggestions from OSL's command dispatchers for {@code command}.
     * Client-only commands are resolved first (they take precedence on the
     * client), then commands from the server-sent merged dispatcher. Returns
     * {@code null} when the command is not an OSL command.
     */
    public static CompletableFuture<Suggestions> clientCommandSuggestions(Object connection, String command) {
        if (connection == null || command == null) {
            return null;
        }

        String root = ExternalSuggestions.rootCommand(command);
        if (root.isEmpty()) {
            return null;
        }

        Object source = invokeNoArg(connection, "getSuggestionProvider");
        if (source == null) {
            return null;
        }

        Object clientDispatcher = staticDispatcher(CLIENT_COMMANDS);
        if (clientDispatcher != null && hasRootChild(clientDispatcher, root)) {
            return requestSuggestions(clientDispatcher, source, command);
        }

        Object mergedDispatcher = invokeNoArg(connection, "getCommands");
        if (mergedDispatcher != null && hasRootChild(mergedDispatcher, root)) {
            return requestSuggestions(mergedDispatcher, source, command);
        }

        return null;
    }

    private static boolean hasRootChild(Object dispatcher, String literal) {
        Object root = invokeNoArg(dispatcher, "getRoot");
        if (root == null) {
            return false;
        }
        Object children = invokeNoArg(root, "getChildren");
        if (!(children instanceof Collection)) {
            return false;
        }
        for (Object child : (Collection<?>) children) {
            Object childLiteral = invokeNoArg(child, "getLiteral");
            if (literal.equals(childLiteral)) {
                return true;
            }
        }
        return false;
    }

    private static CompletableFuture<Suggestions> requestSuggestions(
            Object dispatcher, Object source, String command) {
        if (BRIGADIER_COMMANDS == null) {
            return null;
        }
        try {
            for (Method method : BRIGADIER_COMMANDS.getMethods()) {
                if (!"getSuggestions".equals(method.getName())
                        || method.getParameterTypes().length != 3) {
                    continue;
                }
                Object result = method.invoke(null, dispatcher, source, command);
                if (result instanceof CompletableFuture) {
                    return convertFuture((CompletableFuture<?>) result);
                }
                return null;
            }
        } catch (Throwable ignored) {
            // Fall through to server suggestions.
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static CompletableFuture<Suggestions> convertFuture(CompletableFuture<?> future) {
        CompletableFuture<Suggestions> converted = new CompletableFuture<>();
        ((CompletableFuture<Object>) future).whenComplete((value, throwable) -> {
            if (throwable != null) {
                Throwable cause = throwable.getCause() != null ? throwable.getCause() : throwable;
                converted.completeExceptionally(cause);
                return;
            }
            try {
                converted.complete(convertSuggestions(value));
            } catch (Throwable t) {
                converted.completeExceptionally(t);
            }
        });
        return converted;
    }

    static Suggestions convertSuggestions(Object oslSuggestions) {
        if (oslSuggestions == null) {
            return new Suggestions(StringRange.at(0), Collections.emptyList());
        }

        StringRange fallbackRange = convertRange(invokeNoArg(oslSuggestions, "getRange"));
        if (fallbackRange == null) {
            fallbackRange = StringRange.at(0);
        }

        Object list = invokeNoArg(oslSuggestions, "getList");
        List<Suggestion> suggestions = new ArrayList<>();
        if (list instanceof Collection) {
            for (Object item : (Collection<?>) list) {
                if (item == null) continue;
                Object text = invokeNoArg(item, "getText");
                if (!(text instanceof String)) continue;

                StringRange range = convertRange(invokeNoArg(item, "getRange"));
                if (range == null) range = fallbackRange;

                suggestions.add(new Suggestion(range, (String) text,
                        convertTooltip(invokeNoArg(item, "getTooltip"))));
            }
        }
        return new Suggestions(fallbackRange, suggestions);
    }

    private static StringRange convertRange(Object range) {
        if (range == null) {
            return null;
        }
        Object start = invokeNoArg(range, "getStart");
        Object end = invokeNoArg(range, "getEnd");
        if (!(start instanceof Number) || !(end instanceof Number)) {
            return null;
        }
        return StringRange.between(((Number) start).intValue(), ((Number) end).intValue());
    }

    private static Message convertTooltip(Object tooltip) {
        if (tooltip == null) {
            return null;
        }
        Object text = invokeNoArg(tooltip, "getString");
        if (!(text instanceof String)) {
            return null;
        }
        final String value = (String) text;
        return new Message() {
            @Override
            public String getString() {
                return value;
            }
        };
    }

    static Object staticDispatcher(Class<?> commandsClass) {
        if (commandsClass == null) {
            return null;
        }
        try {
            Method method = commandsClass.getMethod("dispatcher");
            if (!Modifier.isStatic(method.getModifiers())) {
                return null;
            }
            return method.invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static void collectRootLiterals(Object dispatcher, Object source, Set<String> names) {
        if (dispatcher == null) {
            return;
        }
        Object root = invokeNoArg(dispatcher, "getRoot");
        if (root == null) {
            return;
        }
        Object children = invokeNoArg(root, "getChildren");
        if (!(children instanceof Collection)) {
            return;
        }

        for (Object child : (Collection<?>) children) {
            if (child == null) {
                continue;
            }
            if (source != null && !canUse(child, source)) {
                continue;
            }
            Object literal = invokeNoArg(child, "getLiteral");
            if (!(literal instanceof String)) {
                continue;
            }
            String name = (String) literal;
            if (!name.isEmpty()) {
                names.add(name);
            }
        }
    }

    private static boolean canUse(Object node, Object source) {
        try {
            for (Method method : node.getClass().getMethods()) {
                if (!"canUse".equals(method.getName()) || method.getParameterTypes().length != 1) {
                    continue;
                }
                Object result = method.invoke(node, source);
                return !(result instanceof Boolean) || (Boolean) result;
            }
        } catch (Throwable ignored) {
            // Fall through and keep the command visible.
        }
        return true;
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) {
            return null;
        }
        try {
            Method method = target.getClass().getMethod(name);
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Class<?> findClass(String name) {
        try {
            return Class.forName(name, false, OrnitheCommands.class.getClassLoader());
        } catch (Throwable ignored) {
            return null;
        }
    }
}
