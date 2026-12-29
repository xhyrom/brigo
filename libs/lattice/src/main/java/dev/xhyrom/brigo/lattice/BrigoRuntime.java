package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.compat.CompatRegistry;
import dev.xhyrom.brigo.compat.VersionedDefinitions;
import dev.xhyrom.brigo.config.BrigoConfig;
import dev.xhyrom.brigo.glyph.BlockCoordinates;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.relay.CommandTreeCodec;
import dev.xhyrom.brigo.relay.PayloadChannel;
import dev.xhyrom.brigo.relay.ProtocolException;
import dev.xhyrom.brigo.relay.TabCompleteQueue;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Client-side runtime orchestrating the pure libraries: it loads the client
 * configuration and the versioned definition catalog for the running Minecraft
 * version, owns the local command dispatcher and suggestion provider, decodes
 * server command tree payloads and keeps the server tab-completion request
 * queue.
 *
 * <p>Version adapters call {@link #init(Platform, ClientBackend)} once at
 * startup and delegate their network/GUI hooks to the static handlers. The
 * runtime stays pure Java: no {@code net.minecraft} or loader imports.</p>
 */
public final class BrigoRuntime {
    private static final TaggedLogger LOGGER = Logger.tag("brigo");

    /** FIFO pairing of server tab-complete requests with their responses. */
    private static final TabCompleteQueue TAB_COMPLETES = new TabCompleteQueue();

    private static volatile Platform platform;
    private static volatile ClientBackend backend;
    private static volatile VersionedDefinitions definitions;
    private static volatile CommandDispatcher<ISuggestionProvider> dispatcher;
    private static volatile ISuggestionProvider suggestions;
    private static volatile boolean fallbackRequested;
    private static volatile boolean serverTreeReceived;
    private static volatile Set<String> serverCommandNames = Collections.emptySet();
    private static volatile Set<String> externalCommandNames = Collections.emptySet();

    private BrigoRuntime() {
    }

    /**
     * Loads the client configuration from
     * {@code platform.configDir().resolve("brigo.properties")}, initializes the
     * definition catalog for {@link Platform#minecraftVersion()} and prepares
     * the local dispatcher/provider for fallback handling.
     *
     * <p>Safe to call again; every call resets the runtime state.</p>
     */
    public static synchronized void init(Platform platform, ClientBackend clientBackend) {
        Objects.requireNonNull(platform, "platform");
        Objects.requireNonNull(clientBackend, "clientBackend");

        BrigoRuntime.platform = platform;
        BrigoRuntime.backend = clientBackend;
        // Drop pending requests from a previous connection before arming the
        // new runtime state; their resolves complete empty.
        TAB_COMPLETES.clear();
        BrigoRuntime.fallbackRequested = false;
        BrigoRuntime.serverTreeReceived = false;
        BrigoRuntime.serverCommandNames = Collections.emptySet();
        BrigoRuntime.externalCommandNames = Collections.emptySet();

        loadConfig(platform.configDir());

        ArgumentTypes.init();
        definitions = VersionedDefinitions.load(platform.minecraftVersion(), platform::isModLoaded);
        CompatRegistry.init(definitions);

        dispatcher = new CommandDispatcher<>();
        suggestions = new RuntimeSuggestionProvider(clientBackend);

        LOGGER.info("Brigo runtime initialized (Minecraft {}, loader {}).",
                platform.minecraftVersion(), platform.loaderId());
    }

    private static void loadConfig(Path configDir) {
        if (configDir == null) {
            LOGGER.warn("No configuration directory provided; using default Brigo configuration.");
            return;
        }

        BrigoConfig.load(configDir.resolve("brigo.properties"));
    }

    /**
     * The loaded versioned definition catalog, or {@code null} before
     * {@link #init(Platform, ClientBackend)}.
     */
    public static VersionedDefinitions definitions() {
        return definitions;
    }

    /**
     * The loaded client configuration.
     */
    public static BrigoConfig config() {
        return BrigoConfig.INSTANCE;
    }

    /**
     * The local client command dispatcher. Starts empty and is replaced by
     * decoded server tree payloads or filled with local fallback commands; a
     * payload that fails to decode never replaces it.
     */
    public static CommandDispatcher<ISuggestionProvider> dispatcher() {
        return dispatcher;
    }

    /**
     * The pure suggestion provider used as the dispatcher's parse source and
     * {@code ask_server} callback target.
     */
    public static ISuggestionProvider suggestions() {
        return suggestions;
    }

    /**
     * Handles a {@link PayloadChannel#COMMANDS} payload.
     *
     * <p>A valid versioned tree replaces the local dispatcher. Payloads from
     * old/incompatible Brigo versions and malformed bytes are rejected and the
     * local dispatcher stays intact, so local/vanilla fallback handling
     * continues without desynchronizing.</p>
     *
     * <p>Thread safety: call from the packet-handler thread; the dispatcher
     * reference is swapped atomically (never mutated in place), so the client
     * thread can keep parsing the previous tree.</p>
     */
    public static void handlePayload(byte[] bytes) {
        if (dispatcher == null) {
            LOGGER.warn("Received a Brigo command tree payload before runtime initialization; ignoring it.");
            return;
        }
        if (bytes == null || bytes.length == 0) {
            LOGGER.warn("Received an empty Brigo command tree payload");
            return;
        }

        RootCommandNode<ISuggestionProvider> root;
        try {
            root = CommandTreeCodec.decode(bytes);
        } catch (ProtocolException e) {
            // Old/incompatible/malformed payload: keep the local dispatcher so
            // local and vanilla handling continue.
            LOGGER.warn(e, "Ignoring incompatible Brigo command tree payload: {}", e.getMessage());
            return;
        }

        // Swap the whole dispatcher (never mutate a live tree): the client
        // thread may be parsing the previous one right now.
        synchronized (BrigoRuntime.class) {
            serverCommandNames = rootCommandNames(root);
            applyExternalCommands(root, externalCommandNames);
            dispatcher = new CommandDispatcher<>(root);
            serverTreeReceived = true;
        }
        LOGGER.info("Loaded server command tree ({} root commands).", root.getChildren().size());
    }

    /**
     * Re-reads client-side commands registered through a loader API that
     * bypasses vanilla command registration (for example OSL or Forge client
     * commands) and merges them into the local dispatcher.
     */
    public static void refreshExternalCommands() {
        ClientBackend current = backend;
        if (current == null) {
            return;
        }

        Collection<String> names;
        try {
            names = current.getExternalCommandNames();
        } catch (Throwable t) {
            LOGGER.debug(t, "Failed to read external client commands");
            return;
        }
        mergeExternalCommands(names);
    }

    /**
     * Merges command names discovered from a loader-specific command registry
     * into the local dispatcher, adding a generic greedy argument for any
     * command Brigo does not already know.
     */
    public static void mergeExternalCommands(Collection<String> names) {
        Set<String> normalized = normalizeCommandNames(names);
        synchronized (BrigoRuntime.class) {
            if (normalized.equals(externalCommandNames)) {
                return;
            }
            externalCommandNames = normalized;

            CommandDispatcher<ISuggestionProvider> current = dispatcher;
            if (current == null) {
                return;
            }

            RootCommandNode<ISuggestionProvider> replacement = copyRoot(current.getRoot());
            applyExternalCommands(replacement, normalized);
            dispatcher = new CommandDispatcher<>(replacement);
        }
    }

    private static Set<String> normalizeCommandNames(Collection<String> names) {
        if (names == null || names.isEmpty()) {
            return Collections.emptySet();
        }

        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String name : names) {
            if (name == null) continue;
            String value = name.startsWith("/") ? name.substring(1) : name;
            if (!value.isEmpty()) normalized.add(value);
        }
        return normalized;
    }

    private static Set<String> rootCommandNames(RootCommandNode<?> root) {
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (CommandNode<?> child : root.getChildren()) {
            String name = child.getName();
            if (name != null && !name.isEmpty()) names.add(name);
        }
        return names;
    }

    private static RootCommandNode<ISuggestionProvider> copyRoot(RootCommandNode<ISuggestionProvider> root) {
        RootCommandNode<ISuggestionProvider> copy = new RootCommandNode<>();
        for (CommandNode<ISuggestionProvider> child : root.getChildren()) {
            copy.addChild(child);
        }
        return copy;
    }

    private static void applyExternalCommands(RootCommandNode<ISuggestionProvider> root, Set<String> names) {
        for (String name : names) {
            if (root.getChild(name) != null) continue;
            LiteralCommandNode<ISuggestionProvider> node = CompatRegistry.createClientCommandOrFallback(name);
            if (node != null) root.addChild(node);
        }
    }

    /**
     * Drains the oldest pending server tab-completion request with the
     * server's matches. Extra responses without a pending request are ignored.
     *
     * <p>Thread safety: call this from the thread that owns the suggestion
     * session (the client thread the packet handler schedules onto). The queue
     * itself is synchronized, but completions run inline on the calling
     * thread — the suggestion session updates its UI state and fallback
     * registration swaps the dispatcher, so no live command tree is ever
     * mutated in place.</p>
     */
    public static void handleTabComplete(String[] matches) {
        TAB_COMPLETES.complete(matches);
    }

    /**
     * Requests server suggestions for {@code command} through the shared FIFO
     * queue, sending the request packet via the active {@link ClientBackend}.
     *
     * <p>Returns an empty result when the runtime is not initialized.</p>
     */
    public static CompletableFuture<Suggestions> requestTabComplete(String command) {
        ClientBackend current = backend;
        if (current == null) {
            return Suggestions.empty();
        }

        return TAB_COMPLETES.request(command, current::sendTabCompleteRequest);
    }

    /**
     * Registers local fallback commands from the server's own command list
     * when no command tree payload has arrived (vanilla servers without Brigo).
     *
     * <p>Known commands reuse their compatibility definition; everything else
     * gets a generic greedy argument with server-side suggestions. Fires while
     * the dispatcher is empty and no fallback attempt is in flight; an attempt
     * that yields nothing usable (including a send that failed) allows a later
     * call to retry.</p>
     */
    public static synchronized void ensureFallbackCommands() {
        CommandDispatcher<ISuggestionProvider> current = dispatcher;
        if (current == null || fallbackRequested || serverTreeReceived) {
            return;
        }

        ClientBackend currentBackend = backend;
        if (currentBackend == null) {
            return;
        }

        LOGGER.info("Requesting the server command list for local fallback commands.");

        // The response is drained like any other tab completion; the version
        // adapter sends it through its "report your commands" hook.
        CompletableFuture<Suggestions> pending = TAB_COMPLETES.request("/",
                command -> currentBackend.sendForcedSuggestions());

        // Marks the in-flight attempt so later calls do not re-send; the
        // completion below re-arms the retry when nothing usable came back
        // (including a send that failed and was completed empty by the queue).
        fallbackRequested = true;

        pending.whenComplete((commands, throwable) -> {
            if (throwable != null || commands == null || commands.isEmpty()) {
                // Nothing usable came back: allow a later call to try again.
                fallbackRequested = false;
                return;
            }
            registerFallbackCommands(commands);
        });
    }

    private static void registerFallbackCommands(Suggestions commands) {
        // Fallback registration races with tree payloads and with the client
        // thread parsing the dispatcher, so build a fresh root and swap the
        // whole dispatcher under the same lock handlePayload uses, never
        // mutating a live tree.
        synchronized (BrigoRuntime.class) {
            CommandDispatcher<ISuggestionProvider> current = dispatcher;
            if (current == null) return;

            // A tree payload may have arrived while the request was in flight.
            if (serverTreeReceived) return;

            // Rebuild from server names so a known compatibility definition
            // replaces any generic node added earlier for an external command.
            RootCommandNode<ISuggestionProvider> replacement = new RootCommandNode<>();
            Set<String> serverNames = new LinkedHashSet<>();

            for (Suggestion suggestion : commands.getList()) {
                String text = suggestion.getText();
                if (text == null || text.isEmpty()) continue;

                String name = text.startsWith("/") ? text.substring(1) : text;
                if (name.isEmpty()) continue;

                serverNames.add(name);
                LiteralCommandNode<ISuggestionProvider> command = CompatRegistry.createClientCommandOrFallback(name);
                if (command != null) replacement.addChild(command);
            }

            serverCommandNames = serverNames;
            applyExternalCommands(replacement, externalCommandNames);
            dispatcher = new CommandDispatcher<>(replacement);
        }
    }

    /**
     * Test hook: clears every runtime field. Package-private on purpose.
     */
    static synchronized void resetForTests() {
        TAB_COMPLETES.clear();
        platform = null;
        backend = null;
        definitions = null;
        dispatcher = null;
        suggestions = null;
        fallbackRequested = false;
        serverTreeReceived = false;
        serverCommandNames = Collections.emptySet();
        externalCommandNames = Collections.emptySet();
    }

    /**
     * The dispatcher's parse source: server suggestion requests go through the
     * shared tab-complete queue, every game-data lookup delegates to the
     * {@link ClientBackend}.
     */
    private static final class RuntimeSuggestionProvider implements ISuggestionProvider {
        private final ClientBackend backend;

        RuntimeSuggestionProvider(ClientBackend backend) {
            this.backend = backend;
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer(
                CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder) {
            String input = context.getInput();

            // Client-only commands live in loader-specific dispatchers that have
            // their own suggestion providers; use them unless the server owns a
            // command with the same name. Server definitions take precedence on
            // conflicts, matching modern server-authoritative command trees.
            String root = ExternalSuggestions.rootCommand(input);
            boolean serverOwned = serverCommandNames.contains(root);
            if (!serverOwned) {
                CompletableFuture<Suggestions> local;
                try {
                    local = backend.getExternalCommandSuggestions(input);
                } catch (Throwable t) {
                    LOGGER.debug(t, "Failed to read external client command suggestions");
                    local = null;
                }
                if (local != null) {
                    return local;
                }
            }

            if (!BrigoConfig.isAskServer()) {
                return suggestionsBuilder.buildFuture();
            }

            return requestTabComplete(input);
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestionsFromServer() {
            return requestTabComplete("/");
        }

        @Override
        public Collection<String> getPlayerNames() {
            return backend.getPlayerNames();
        }

        @Override
        public Collection<String> getScoreboardObjectives() {
            return backend.getScoreboardObjectives();
        }

        @Override
        public Collection<String> getScoreboardTeams() {
            return backend.getScoreboardTeams();
        }

        @Override
        public Collection<String> getRecipes() {
            return backend.getRecipes();
        }

        @Override
        public Collection<String> getAdvancements() {
            return backend.getAdvancements();
        }

        @Override
        public Collection<String> getCommandNames() {
            return backend.getCommandNames();
        }

        @Override
        public Collection<String> getGameRules() {
            return backend.getGameRules();
        }

        @Override
        public Collection<String> getRegistryValues(RegistryKind kind) {
            return backend.getRegistryValues(kind);
        }

        @Override
        public Collection<String> getScoreboardDisplaySlots() {
            return backend.getScoreboardDisplaySlots();
        }

        @Override
        public Collection<String> getScoreCriteria() {
            return backend.getScoreCriteria();
        }

        @Override
        public Collection<String> getStatTypes() {
            return backend.getStatTypes();
        }

        @Override
        public Collection<String> getSoundCategories() {
            return backend.getSoundCategories();
        }

        @Override
        public Collection<String> getTeamOptionValues(String option) {
            return backend.getTeamOptionValues(option);
        }

        @Override
        public Collection<String> getEntitySelectorOptions() {
            return backend.getEntitySelectorOptions();
        }

        @Override
        public Collection<String> getEntitySelectorShorthands() {
            return backend.getEntitySelectorShorthands();
        }

        @Override
        public Collection<String> getEntitySelectorGameModes() {
            return backend.getEntitySelectorGameModes();
        }

        @Override
        public Collection<String> getTeamOptions() {
            return backend.getTeamOptions();
        }

        @Override
        public Collection<String> getItemSlots(boolean block) {
            return backend.getItemSlots(block);
        }

        @Override
        public boolean isBooleanGameRule(String rule) {
            return backend.isBooleanGameRule(rule);
        }

        @Override
        public BlockCoordinates getTargetedBlock() {
            return backend.getTargetedBlock();
        }
    }
}
