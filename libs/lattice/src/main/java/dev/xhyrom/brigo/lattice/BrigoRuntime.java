package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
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
import dev.xhyrom.brigo.util.SuggestionProviders;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Objects;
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
        BrigoRuntime.fallbackRequested = false;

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

        try {
            RootCommandNode<ISuggestionProvider> root = CommandTreeCodec.decode(bytes);
            dispatcher = new CommandDispatcher<>(root);
            LOGGER.info("Loaded server command tree ({} root commands).", root.getChildren().size());
        } catch (ProtocolException e) {
            // Old/incompatible/malformed payload: keep the local dispatcher so
            // local and vanilla handling continue.
            LOGGER.warn(e, "Ignoring incompatible Brigo command tree payload: {}", e.getMessage());
        }
    }

    /**
     * Drains the oldest pending server tab-completion request with the
     * server's matches. Extra responses without a pending request are ignored.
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
     * gets a generic greedy argument with server-side suggestions. Only fires
     * once per runtime initialization and only while the dispatcher is empty.</p>
     */
    public static synchronized void ensureFallbackCommands() {
        CommandDispatcher<ISuggestionProvider> current = dispatcher;
        if (current == null || fallbackRequested) {
            return;
        }
        if (!current.getRoot().getChildren().isEmpty()) {
            return;
        }

        ClientBackend currentBackend = backend;
        if (currentBackend == null) {
            return;
        }

        fallbackRequested = true;
        LOGGER.info("Requesting the server command list for local fallback commands.");

        // The response is drained like any other tab completion; the version
        // adapter sends it through its "report your commands" hook.
        CompletableFuture<Suggestions> pending = TAB_COMPLETES.request("/",
                command -> currentBackend.sendForcedSuggestions());

        pending.whenComplete((commands, throwable) -> {
            if (throwable != null || commands == null) return;
            registerFallbackCommands(commands);
        });
    }

    private static void registerFallbackCommands(Suggestions commands) {
        CommandDispatcher<ISuggestionProvider> current = dispatcher;
        if (current == null) return;

        // A tree payload may have arrived while the request was in flight.
        if (!current.getRoot().getChildren().isEmpty()) return;

        for (Suggestion suggestion : commands.getList()) {
            String text = suggestion.getText();
            if (text == null || text.isEmpty()) continue;

            String name = text.startsWith("/") ? text.substring(1) : text;
            if (name.isEmpty()) continue;

            LiteralCommandNode<ISuggestionProvider> compatCommand = CompatRegistry.createClientCommand(name);

            if (compatCommand != null) {
                current.getRoot().addChild(compatCommand);
                continue;
            }

            current.register(LiteralArgumentBuilder.<ISuggestionProvider>literal(name)
                    .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument("params",
                            StringArgumentType.greedyString())
                            .suggests(SuggestionProviders.ASK_SERVER)));
        }
    }

    /**
     * Test hook: clears every runtime field. Package-private on purpose.
     */
    static synchronized void resetForTests() {
        platform = null;
        backend = null;
        definitions = null;
        dispatcher = null;
        suggestions = null;
        fallbackRequested = false;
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
            if (!BrigoConfig.isAskServer()) {
                return suggestionsBuilder.buildFuture();
            }

            return requestTabComplete(context.getInput());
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
        public boolean isBooleanGameRule(String rule) {
            return backend.isBooleanGameRule(rule);
        }

        @Override
        public BlockCoordinates getTargetedBlock() {
            return backend.getTargetedBlock();
        }
    }
}
