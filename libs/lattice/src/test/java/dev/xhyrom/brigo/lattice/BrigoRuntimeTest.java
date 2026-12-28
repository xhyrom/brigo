package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.config.BrigoConfig;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.relay.CommandTreeCodec;
import dev.xhyrom.brigo.util.SuggestionProviders;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrigoRuntimeTest {
    @TempDir
    Path tempDir;

    @BeforeAll
    static void initTypes() {
        ArgumentTypes.init();
    }

    @BeforeEach
    void resetRuntime() {
        BrigoRuntime.resetForTests();
    }

    @Test
    void initializesRuntimeFromPlatform() {
        BrigoRuntime.init(platform(tempDir), new FakeBackend());

        assertNotNull(BrigoRuntime.definitions());
        assertEquals("1.12.2", BrigoRuntime.definitions().getMinecraftVersion());
        assertFalse(BrigoRuntime.definitions().getCommandNames().isEmpty());
        assertNotNull(BrigoRuntime.dispatcher());
        assertNotNull(BrigoRuntime.suggestions());
        assertTrue(BrigoRuntime.dispatcher().getRoot().getChildren().isEmpty());
    }

    @Test
    void loadsConfigFromPlatformConfigDir() throws IOException {
        Files.write(tempDir.resolve("brigo.properties"),
                "suggestions.line-limit=3\nsuggestions.auto-open=false\n".getBytes(StandardCharsets.UTF_8));

        BrigoRuntime.init(platform(tempDir), new FakeBackend());

        assertEquals(3, BrigoConfig.getLineLimit());
        assertFalse(BrigoConfig.isAutoOpen());
    }

    @Test
    void createsDefaultConfigFileWhenMissing() {
        BrigoRuntime.init(platform(tempDir), new FakeBackend());

        assertTrue(Files.exists(tempDir.resolve("brigo.properties")));
        assertEquals(10, BrigoConfig.getLineLimit());
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(NullPointerException.class, () -> BrigoRuntime.init(null, new FakeBackend()));
        assertThrows(NullPointerException.class, () -> BrigoRuntime.init(platform(tempDir), null));
    }

    @Test
    void payloadReplacesLocalDispatcher() {
        BrigoRuntime.init(platform(tempDir), new FakeBackend());

        BrigoRuntime.handlePayload(CommandTreeCodec.encode(tree("ping")));

        assertNotNull(BrigoRuntime.dispatcher().getRoot().getChild("ping"));
    }

    @Test
    void payloadDecodeFailureKeepsLocalDispatcherIntact() {
        BrigoRuntime.init(platform(tempDir), new FakeBackend());

        byte[] good = CommandTreeCodec.encode(tree("ping"));
        BrigoRuntime.handlePayload(good);
        CommandDispatcher<ISuggestionProvider> loaded = BrigoRuntime.dispatcher();
        assertEquals(1, loaded.getRoot().getChildren().size());

        // An old pre-versioning peer sends the bare node payload (header stripped).
        byte[] legacy = Arrays.copyOfRange(good, 5, good.length);
        BrigoRuntime.handlePayload(legacy);
        // Null, empty and garbage payloads must be handled gracefully too.
        BrigoRuntime.handlePayload(null);
        BrigoRuntime.handlePayload(new byte[0]);
        BrigoRuntime.handlePayload(new byte[]{(byte) 0xDE, (byte) 0xAD});

        assertSame(loaded, BrigoRuntime.dispatcher());
        assertNotNull(loaded.getRoot().getChild("ping"));

        // The session strips the "/" prefix before parsing; do the same here.
        ParseResults<ISuggestionProvider> parse =
                BrigoRuntime.dispatcher().parse("ping", BrigoRuntime.suggestions());
        assertFalse(parse.getReader().canRead());
    }

    @Test
    void ensureFallbackCommandsBuildsLocalCommandsFromServerNames() {
        FakeBackend backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);

        BrigoRuntime.ensureFallbackCommands();

        assertEquals(1, backend.forcedSuggestionsSent);
        assertTrue(backend.sentTabRequests.isEmpty());

        CommandDispatcher<ISuggestionProvider> liveDispatcher = BrigoRuntime.dispatcher();
        BrigoRuntime.handleTabComplete(new String[]{"worldborder", "myplugin_home"});

        // Registration swaps a fresh root instead of mutating the live tree.
        assertNotSame(liveDispatcher, BrigoRuntime.dispatcher());

        RootCommandNode<ISuggestionProvider> root = BrigoRuntime.dispatcher().getRoot();

        // Known commands reuse their compatibility definition.
        CommandNode<ISuggestionProvider> compat = root.getChild("worldborder");
        assertNotNull(compat);
        assertTrue(compat.getChildren().size() > 1, "compat definition should keep its real arguments");

        // Unknown commands get the generic greedy parameter with server suggestions.
        CommandNode<ISuggestionProvider> generic = root.getChild("myplugin_home");
        assertNotNull(generic);
        CommandNode<ISuggestionProvider> params = generic.getChild("params");
        assertTrue(params instanceof ArgumentCommandNode);
        ArgumentCommandNode<ISuggestionProvider, ?> argument =
                (ArgumentCommandNode<ISuggestionProvider, ?>) params;
        assertEquals(StringArgumentType.StringType.GREEDY_PHRASE,
                ((StringArgumentType) argument.getType()).getType());
        assertSame(SuggestionProviders.ASK_SERVER, argument.getCustomSuggestions());

        int sizeAfterFirstRun = root.getChildren().size();
        BrigoRuntime.ensureFallbackCommands();
        assertEquals(sizeAfterFirstRun, BrigoRuntime.dispatcher().getRoot().getChildren().size());
    }

    @Test
    void externalCommandsAreMergedAndSurviveTreeAndFallback() {
        FakeBackend backend = new FakeBackend();
        backend.externalCommandNames.addAll(Arrays.asList("/oslcmd", "oslalias"));
        BrigoRuntime.init(platform(tempDir), backend);

        BrigoRuntime.refreshExternalCommands();

        CommandNode<ISuggestionProvider> external =
                BrigoRuntime.dispatcher().getRoot().getChild("oslcmd");
        assertNotNull(external);
        assertNotNull(external.getChild("params"));
        assertNotNull(BrigoRuntime.dispatcher().getRoot().getChild("oslalias"));

        // A server tree arriving later keeps the local external commands.
        BrigoRuntime.handlePayload(CommandTreeCodec.encode(tree("ping")));
        RootCommandNode<ISuggestionProvider> root = BrigoRuntime.dispatcher().getRoot();
        assertNotNull(root.getChild("ping"));
        assertNotNull(root.getChild("oslcmd"));

        // Fallback registration must still request server commands when only
        // external commands exist, and preserve them afterwards.
        BrigoRuntime.resetForTests();
        FakeBackend fallbackBackend = new FakeBackend();
        fallbackBackend.externalCommandNames.addAll(Arrays.asList("oslcmd", "worldborder"));
        BrigoRuntime.init(platform(tempDir), fallbackBackend);
        BrigoRuntime.refreshExternalCommands();

        BrigoRuntime.ensureFallbackCommands();
        assertEquals(1, fallbackBackend.forcedSuggestionsSent);

        BrigoRuntime.handleTabComplete(new String[]{"worldborder", "myplugin_home"});
        root = BrigoRuntime.dispatcher().getRoot();
        assertNotNull(root.getChild("oslcmd"));
        assertNotNull(root.getChild("worldborder"));
        assertTrue(root.getChild("worldborder").getChildren().size() > 1,
                "server fallback compat definition should replace the generic external node");
        assertNotNull(root.getChild("myplugin_home"));
    }

    @Test
    void ensureFallbackCommandsSkipsWhenTreePresentAndHandlesEmptyResponses() {
        FakeBackend backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);

        // A tree payload already arrived: fallback must not touch the dispatcher.
        BrigoRuntime.handlePayload(CommandTreeCodec.encode(tree("ping")));
        BrigoRuntime.ensureFallbackCommands();

        assertEquals(0, backend.forcedSuggestionsSent);
        assertEquals(1, BrigoRuntime.dispatcher().getRoot().getChildren().size());

        // Empty and null server responses register nothing and never throw.
        BrigoRuntime.resetForTests();
        backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);
        BrigoRuntime.ensureFallbackCommands();
        BrigoRuntime.handleTabComplete(new String[0]);
        assertEquals(0, BrigoRuntime.dispatcher().getRoot().getChildren().size());

        BrigoRuntime.resetForTests();
        backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);
        BrigoRuntime.ensureFallbackCommands();
        BrigoRuntime.handleTabComplete(null);
        assertEquals(0, BrigoRuntime.dispatcher().getRoot().getChildren().size());
    }

    @Test
    void fallbackRetriesAfterAnUnusableResponse() {
        FakeBackend backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);

        // A failed send completes empty: nothing registers and a later call
        // must be able to retry instead of being disabled for this init.
        backend.failNextForcedSend = true;
        BrigoRuntime.ensureFallbackCommands();
        assertEquals(1, backend.forcedSuggestionsSent);
        assertEquals(0, BrigoRuntime.dispatcher().getRoot().getChildren().size());

        BrigoRuntime.ensureFallbackCommands();
        assertEquals(2, backend.forcedSuggestionsSent);
        BrigoRuntime.handleTabComplete(new String[]{"myplugin_home"});

        assertNotNull(BrigoRuntime.dispatcher().getRoot().getChild("myplugin_home"));
    }

    @Test
    void requestTabCompleteSurvivesAFailingSend() {
        FakeBackend backend = new FakeBackend();
        backend.failNextTabSend = true;
        BrigoRuntime.init(platform(tempDir), backend);

        CompletableFuture<Suggestions> pending = BrigoRuntime.requestTabComplete("/give ");

        // The failed send resolves empty instead of leaving a dangling entry.
        assertTrue(pending.isDone());
        assertTrue(pending.join().getList().isEmpty());

        // The runtime stays usable and the dispatcher untouched.
        assertNotNull(BrigoRuntime.dispatcher());
        assertTrue(BrigoRuntime.dispatcher().getRoot().getChildren().isEmpty());
    }

    @Test
    void requestTabCompleteUsesSharedQueue() {
        // Before initialization the request degrades to an empty result.
        CompletableFuture<Suggestions> uninitialized = BrigoRuntime.requestTabComplete("/give ");
        assertTrue(uninitialized.isDone());
        assertTrue(uninitialized.join().isEmpty());

        FakeBackend backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);

        CompletableFuture<Suggestions> pending = BrigoRuntime.requestTabComplete("/give ");
        assertFalse(pending.isDone());
        assertEquals(Collections.singletonList("/give "), backend.sentTabRequests);

        BrigoRuntime.handleTabComplete(new String[]{"diamond"});
        assertTrue(pending.isDone());

        Suggestions suggestions = pending.join();
        assertEquals(StringRange.between(6, 6), suggestions.getRange());
        assertEquals(Collections.singletonList("diamond"), texts(suggestions));
    }

    @Test
    void reinitializingClearsPendingTabRequestsAndTree() {
        FakeBackend firstBackend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), firstBackend);
        BrigoRuntime.handlePayload(CommandTreeCodec.encode(tree("old")));

        CompletableFuture<Suggestions> stale = BrigoRuntime.requestTabComplete("/give ");
        assertFalse(stale.isDone());

        FakeBackend nextBackend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), nextBackend);

        // The old connection's pending request resolves empty instead of
        // stealing the first response on the new connection.
        assertTrue(stale.isDone());
        assertTrue(stale.join().getList().isEmpty());
        assertTrue(BrigoRuntime.dispatcher().getRoot().getChildren().isEmpty());

        CompletableFuture<Suggestions> fresh = BrigoRuntime.requestTabComplete("/tp ");
        assertEquals(Collections.singletonList("/tp "), nextBackend.sentTabRequests);
        BrigoRuntime.handleTabComplete(new String[]{"somewhere"});

        assertTrue(fresh.isDone());
        assertEquals(Collections.singletonList("somewhere"), texts(fresh.join()));
    }

    @Test
    void handlersAreSafeBeforeInitialization() {
        assertNull(BrigoRuntime.dispatcher());
        assertNull(BrigoRuntime.suggestions());
        assertNull(BrigoRuntime.definitions());

        BrigoRuntime.handlePayload(new byte[]{1});
        BrigoRuntime.handleTabComplete(new String[]{"x"});
        BrigoRuntime.ensureFallbackCommands();

        assertNull(BrigoRuntime.dispatcher());
    }

    private static Platform platform(Path configDir) {
        return new Platform() {
            @Override
            public String minecraftVersion() {
                return "1.12.2";
            }

            @Override
            public String loaderId() {
                return "test";
            }

            @Override
            public Path configDir() {
                return configDir;
            }

            @Override
            public boolean isModLoaded(String modId) {
                return "minecraft".equals(modId);
            }
        };
    }

    private static RootCommandNode<ISuggestionProvider> tree(String name) {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        root.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal(name)
                .executes(context -> 0)
                .build());
        return root;
    }

    private static List<String> texts(Suggestions suggestions) {
        List<String> result = new ArrayList<>();
        for (com.mojang.brigadier.suggestion.Suggestion suggestion : suggestions.getList()) {
            result.add(suggestion.getText());
        }
        return result;
    }

    private static final class FakeBackend implements ClientBackend {
        final List<String> sentTabRequests = new ArrayList<>();
        final List<String> externalCommandNames = new ArrayList<>();
        int forcedSuggestionsSent;
        boolean failNextForcedSend;
        boolean failNextTabSend;

        @Override
        public List<String> getExternalCommandNames() {
            return this.externalCommandNames;
        }

        @Override
        public void sendTabCompleteRequest(String command) {
            if (this.failNextTabSend) {
                this.failNextTabSend = false;
                throw new IllegalStateException("connection gone");
            }
            this.sentTabRequests.add(command);
        }

        @Override
        public void sendForcedSuggestions() {
            this.forcedSuggestionsSent++;
            if (this.failNextForcedSend) {
                this.failNextForcedSend = false;
                throw new IllegalStateException("send failed");
            }
        }
    }
}
