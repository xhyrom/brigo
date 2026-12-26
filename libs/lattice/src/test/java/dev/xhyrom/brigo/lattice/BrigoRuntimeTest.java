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

        assertTrue(backend.forcedSuggestionsSent);
        assertTrue(backend.sentTabRequests.isEmpty());

        BrigoRuntime.handleTabComplete(new String[]{"worldborder", "myplugin_home"});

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
        assertEquals(sizeAfterFirstRun, root.getChildren().size());
    }

    @Test
    void ensureFallbackCommandsSkipsWhenTreePresentAndHandlesEmptyResponses() {
        FakeBackend backend = new FakeBackend();
        BrigoRuntime.init(platform(tempDir), backend);

        // A tree payload already arrived: fallback must not touch the dispatcher.
        BrigoRuntime.handlePayload(CommandTreeCodec.encode(tree("ping")));
        BrigoRuntime.ensureFallbackCommands();

        assertFalse(backend.forcedSuggestionsSent);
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
        boolean forcedSuggestionsSent;

        @Override
        public void sendTabCompleteRequest(String command) {
            this.sentTabRequests.add(command);
        }

        @Override
        public void sendForcedSuggestions() {
            this.forcedSuggestionsSent = true;
        }
    }
}
