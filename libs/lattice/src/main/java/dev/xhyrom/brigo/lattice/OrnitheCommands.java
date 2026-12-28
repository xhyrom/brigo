package dev.xhyrom.brigo.lattice;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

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
