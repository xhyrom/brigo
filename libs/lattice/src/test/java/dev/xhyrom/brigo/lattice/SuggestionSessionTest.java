package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import dev.xhyrom.brigo.command.serialization.ArgumentTypes;
import dev.xhyrom.brigo.config.BrigoConfig;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.lattice.ui.SuggestionSession;
import dev.xhyrom.brigo.lattice.ui.SuggestionUiAdapter;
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
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuggestionSessionTest {
    private static final int SCREEN_WIDTH = 400;
    private static final int SCREEN_HEIGHT = 300;
    private static final int INPUT_X = 4;
    private static final int CHAR_WIDTH = 6;

    @TempDir
    Path tempDir;

    private FakeBackend backend;

    @BeforeAll
    static void initTypes() {
        ArgumentTypes.init();
    }

    @BeforeEach
    void setUp() {
        BrigoRuntime.resetForTests();
        backend = new FakeBackend();
        backend.playerNames = Arrays.asList("Alice", "Bob");
        BrigoRuntime.init(platform(tempDir), backend);
    }

    @Test
    void trailingSpaceShowsUsageHintInsteadOfParseError() {
        installCommands(definitionTree("worldborder"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/worldborder set ";
        ui.cursor = ui.text.length();

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();
        session.render(0, 0);

        for (String line : ui.drawn) {
            String lower = line.toLowerCase(Locale.ROOT);
            assertFalse(lower.contains("at position"), () -> "unexpected parse error: " + line);
            assertFalse(lower.contains("expected"), () -> "unexpected parse error: " + line);
            assertFalse(lower.contains("incorrect"), () -> "unexpected parse error: " + line);
        }
        assertTrue(ui.drawn.stream().anyMatch(line -> line.contains("<")),
                () -> "expected a usage hint, drew: " + ui.drawn);
    }

    @Test
    void suggestsExternalClientCommands() {
        backend.externalCommandNames = Collections.singletonList("sk");

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/s";
        ui.cursor = 2;
        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        assertEquals("k", ui.ghost);
        session.render(0, 0);
        assertTrue(ui.drawn.contains("sk"));

        ui.text = "/sk";
        ui.cursor = 3;
        session.updateCommandInfo();
        assertFalse(ui.formatter.apply("/sk", 0).contains("\u00A7c"));
    }

    @Test
    void externalCommandsUseLocalSuggestionsWithoutServerRequest() {
        backend.externalCommandNames = Collections.singletonList("sk");
        backend.externalSuggester = command -> {
            int start = command.lastIndexOf(' ') + 1;
            StringRange range = StringRange.between(start, command.length());
            String prefix = command.substring(start);
            List<Suggestion> suggestions = new ArrayList<>();
            for (String value : Arrays.asList("alpha", "beta")) {
                if (value.startsWith(prefix)) {
                    suggestions.add(new Suggestion(range, value));
                }
            }
            return CompletableFuture.completedFuture(new Suggestions(range, suggestions));
        };

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/sk al";
        ui.cursor = 6;
        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        assertEquals("pha", ui.ghost);
        assertTrue(backend.sentTabRequests.isEmpty());
        session.render(5, 5);
        assertTrue(ui.drawn.contains("alpha"));
    }

    @Test
    void serverCommandDefinitionWinsConflictWithClientCommand() {
        backend.externalCommandNames = Collections.singletonList("sk");
        backend.externalSuggester = command -> {
            throw new AssertionError("local suggestions must not be used for a server-owned command");
        };
        installCommands(askServerTree("sk", "target"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/sk ";
        ui.cursor = 4;
        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        assertEquals(Collections.singletonList("/sk "), backend.sentTabRequests);
        assertNull(ui.ghost);

        BrigoRuntime.handleTabComplete(new String[]{"server_value"});
        assertEquals("server_value", ui.ghost);
    }

    @Test
    void fallbackServerListAlsoWinsConflictWithClientCommand() {
        backend.externalCommandNames = Collections.singletonList("sk");
        backend.externalSuggester = command -> {
            throw new AssertionError("local suggestions must not be used for a server-owned command");
        };
        BrigoRuntime.refreshExternalCommands();
        BrigoRuntime.ensureFallbackCommands();
        BrigoRuntime.handleTabComplete(new String[]{"sk"});

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/sk ";
        ui.cursor = 4;
        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        assertEquals(Collections.singletonList("/sk "), backend.sentTabRequests);
        assertNull(ui.ghost);

        BrigoRuntime.handleTabComplete(new String[]{"fallback_value"});
        assertEquals("fallback_value", ui.ghost);
    }

    @Test
    void showsSuggestionsWithSelectionGhostAndMouseApply() {
        installCommands(literalTree("cmd", "alpha", "bravo", "charlie", "delta", "echo"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/cmd ";
        ui.cursor = 5;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        // The first suggestion is selected and previewed inline.
        assertEquals("alpha", ui.ghost);

        session.render(5, 5);
        assertTrue(ui.drawn.containsAll(Arrays.asList("alpha", "bravo", "charlie", "delta", "echo")),
                () -> "expected the suggestion list, drew: " + ui.drawn);

        // Arrow keys move the selection and the ghost preview follows.
        assertTrue(session.handleKeyPress(SuggestionSession.KEY_DOWN));
        assertEquals("bravo", ui.ghost);

        // Right-click inside the list consumes the click but never applies.
        assertTrue(session.handleMouseClick(40, 240, 1));
        assertEquals("/cmd ", ui.text);

        // Left-click applies the clicked row.
        assertTrue(session.handleMouseClick(40, 240, 0));
        assertEquals("/cmd bravo", ui.text);
        assertEquals(10, ui.cursor);
        assertEquals(10, ui.selectionPos);

        // Clicking anywhere outside the list closes it and lets the click pass.
        assertFalse(session.handleMouseClick(390, 100, 0));
        assertFalse(session.handleMouseScroll(1.0));
    }

    @Test
    void scrollsThroughMoreSuggestionsThanVisibleRows() {
        installCommands(literalTree("cmd", "one", "two", "three", "four", "five", "six"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/cmd ";
        ui.cursor = 5;

        SuggestionSession.CommandSuggestionsConfig config =
                new SuggestionSession.CommandSuggestionsConfig(false, false, 1, 3, true, -1);
        SuggestionSession session = new SuggestionSession(ui, config);
        session.allowSuggestions(true);
        session.updateCommandInfo();
        // Brigadier orders suggestions case-insensitively: five, four, one, six, three, two.
        assertEquals("five", ui.ghost);

        assertTrue(session.handleMouseScroll(-1.0));
        assertEquals("four", ui.ghost);

        assertTrue(session.handleMouseScroll(-1.0));
        assertTrue(session.handleMouseScroll(-1.0));
        assertEquals("six", ui.ghost);

        // Zero delta is ignored, positive delta scrolls back up.
        assertFalse(session.handleMouseScroll(0.0));
        assertTrue(session.handleMouseScroll(1.0));
        assertEquals("six", ui.ghost);

        // Arrow keys keep working from the scrolled position.
        assertTrue(session.handleKeyPress(SuggestionSession.KEY_DOWN));
        assertEquals("three", ui.ghost);

        // With no list there is nothing to scroll.
        session.allowSuggestions(false);
        assertNull(ui.ghost);
        assertFalse(session.handleMouseScroll(-1.0));
    }

    @Test
    void tabAppliesSelectionAndEscapeCloses() {
        installCommands(literalTree("cmd", "alpha", "bravo", "charlie"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/cmd ";
        ui.cursor = 5;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();
        assertEquals("alpha", ui.ghost);

        assertTrue(session.handleKeyPress(SuggestionSession.KEY_TAB));
        assertEquals("/cmd alpha", ui.text);
        assertEquals(10, ui.cursor);
        assertEquals(10, ui.selectionPos);

        // Tab now cycles forward through the list.
        assertTrue(session.handleKeyPress(SuggestionSession.KEY_TAB));
        assertEquals("/cmd bravo", ui.text);

        assertTrue(session.handleKeyPress(SuggestionSession.KEY_ESCAPE));
        assertNull(ui.ghost);
    }

    @Test
    void shiftTabCyclesBackwards() {
        installCommands(literalTree("cmd", "alpha", "bravo", "charlie"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/cmd ";
        ui.cursor = 5;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        assertTrue(session.handleKeyPress(SuggestionSession.KEY_TAB));
        assertEquals("/cmd alpha", ui.text);

        ui.shiftDown = true;
        assertTrue(session.handleKeyPress(SuggestionSession.KEY_TAB));
        assertEquals("/cmd charlie", ui.text);
        assertEquals(12, ui.cursor);
    }

    @Test
    void suggestsPlayerNamesOnTabForPlainText() {
        FakeAdapter ui = new FakeAdapter();
        ui.text = "hello ";
        ui.cursor = 6;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        // Player names are not auto-opened, matching the legacy behavior.
        session.render(5, 5);
        assertTrue(ui.drawn.isEmpty());

        assertTrue(session.handleKeyPress(SuggestionSession.KEY_TAB));
        assertEquals("Alice", ui.ghost);

        session.render(5, 5);
        assertTrue(ui.drawn.contains("Alice"));
        assertTrue(ui.drawn.contains("Bob"));

        assertTrue(session.handleMouseClick(45, 270, 0));
        assertEquals("hello Alice", ui.text);
        assertEquals(11, ui.cursor);
    }

    @Test
    void showsSuggestionsWhenServerResponseArrivesLater() {
        installCommands(askServerTree("warp", "target"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/warp ";
        ui.cursor = 6;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        // The server has not answered yet: nothing is shown.
        assertNull(ui.ghost);
        session.render(5, 5);
        assertTrue(ui.drawn.isEmpty());
        assertEquals(Collections.singletonList("/warp "), backend.sentTabRequests);

        // The response arrives and the suggestions appear on their own.
        BrigoRuntime.handleTabComplete(new String[]{"home"});
        assertEquals("home", ui.ghost);

        session.render(5, 5);
        assertTrue(ui.drawn.contains("home"));
    }

    @Test
    void handlesMissingRuntimeSafely() {
        BrigoRuntime.resetForTests();

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/worldborder ";
        ui.cursor = 13;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();
        session.render(0, 0);

        assertTrue(ui.drawn.isEmpty());
        assertNull(ui.ghost);
    }

    @Test
    void handlesEmptyPlayerNameDataSafely() {
        backend.playerNames = Collections.emptyList();

        FakeAdapter ui = new FakeAdapter();
        ui.text = "hi ";
        ui.cursor = 3;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();
        assertTrue(session.handleKeyPress(SuggestionSession.KEY_TAB));

        assertNull(ui.ghost);
        assertFalse(session.handleMouseScroll(-1.0));
    }

    @Test
    void ghostPreviewCanBeDisabledByConfig() throws IOException {
        Files.write(tempDir.resolve("brigo.properties"),
                "suggestions.ghost-preview=false\n".getBytes(StandardCharsets.UTF_8));
        BrigoRuntime.init(platform(tempDir), backend);

        installCommands(literalTree("cmd", "alpha", "bravo"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/cmd ";
        ui.cursor = 5;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        session.allowSuggestions(true);
        session.updateCommandInfo();

        assertNull(ui.ghost);
        session.render(5, 5);
        assertTrue(ui.drawn.contains("alpha"));
    }

    @Test
    void installsTextFormatterThatHighlightsParsedCommands() {
        installCommands(literalTree("cmd", "alpha"));

        FakeAdapter ui = new FakeAdapter();
        ui.text = "/cmd alpha";
        ui.cursor = 10;

        SuggestionSession session = new SuggestionSession(ui, chatConfig());
        assertNotNull(ui.formatter);

        // Without a parse the formatter passes text through unchanged.
        assertEquals("plain", ui.formatter.apply("plain", 0));

        session.updateCommandInfo();
        // With a parse the input is highlighted: gray base color, colored argument.
        String formatted = ui.formatter.apply("/cmd alpha", 0);
        assertTrue(formatted.startsWith("\u00A77"), () -> "expected gray prefix, got: " + formatted);
        assertTrue(formatted.contains("alpha"));
    }

    private void installCommands(RootCommandNode<ISuggestionProvider> root) {
        BrigoRuntime.handlePayload(CommandTreeCodec.encode(root));
    }

    private static RootCommandNode<ISuggestionProvider> definitionTree(String literal) {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        LiteralCommandNode<ISuggestionProvider> command = BrigoRuntime.definitions().getCompatCommand(literal);
        assertNotNull(command, () -> "missing definition for " + literal);
        root.addChild(command);
        return root;
    }

    private static RootCommandNode<ISuggestionProvider> literalTree(String name, String... children) {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        LiteralArgumentBuilder<ISuggestionProvider> command = LiteralArgumentBuilder.literal(name);
        for (String child : children) {
            command.then(LiteralArgumentBuilder.<ISuggestionProvider>literal(child).executes(context -> 0));
        }
        root.addChild(command.build());
        return root;
    }

    private static RootCommandNode<ISuggestionProvider> askServerTree(String name, String argument) {
        RootCommandNode<ISuggestionProvider> root = new RootCommandNode<>();
        root.addChild(LiteralArgumentBuilder.<ISuggestionProvider>literal(name)
                .then(RequiredArgumentBuilder.<ISuggestionProvider, String>argument(argument, com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests(SuggestionProviders.ASK_SERVER))
                .build());
        return root;
    }

    private static SuggestionSession.CommandSuggestionsConfig chatConfig() {
        return new SuggestionSession.CommandSuggestionsConfig(
                false, false, 1, BrigoConfig.getLineLimit(),
                BrigoConfig.isAnchorToBottom(), BrigoConfig.getFillColor());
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

    private static final class FakeAdapter implements SuggestionUiAdapter {
        String text = "";
        int cursor;
        int selectionPos;
        String ghost;
        BiFunction<String, Integer, String> formatter = (text, offset) -> text;
        boolean shiftDown;
        final List<String> drawn = new ArrayList<>();
        final List<String> tooltips = new ArrayList<>();

        @Override
        public String getText() {
            return this.text;
        }

        @Override
        public int getCursorPosition() {
            return this.cursor;
        }

        @Override
        public void setText(String text) {
            this.text = text;
        }

        @Override
        public void setCursorPosition(int position) {
            this.cursor = position;
        }

        @Override
        public void setSelectionPos(int position) {
            this.selectionPos = position;
        }

        @Override
        public int screenX(int position) {
            int pos = Math.max(0, Math.min(position, this.text.length()));
            return INPUT_X + plainWidth(this.text.substring(0, pos));
        }

        @Override
        public void setGhostSuggestion(String suggestion) {
            this.ghost = suggestion;
        }

        @Override
        public void setTextFormatter(BiFunction<String, Integer, String> formatter) {
            this.formatter = formatter;
        }

        @Override
        public int getScreenWidth() {
            return SCREEN_WIDTH;
        }

        @Override
        public int getScreenHeight() {
            return SCREEN_HEIGHT;
        }

        @Override
        public int getStringWidth(String text) {
            return plainWidth(text);
        }

        @Override
        public void drawRect(int x1, int y1, int x2, int y2, int color) {
        }

        @Override
        public void drawString(String text, int x, int y, int color) {
            this.drawn.add(text);
        }

        @Override
        public void drawHoveringText(String text, int x, int y) {
            this.tooltips.add(text);
        }

        @Override
        public boolean isShiftDown() {
            return this.shiftDown;
        }

        private static int plainWidth(String text) {
            // Formatting tokens do not count towards the width, like FontRenderer.
            return text.replaceAll("\u00A7.", "").length() * CHAR_WIDTH;
        }
    }

    private interface ExternalSuggester {
        CompletableFuture<Suggestions> suggest(String command);
    }

    private static final class FakeBackend implements ClientBackend {
        Collection<String> playerNames = Collections.emptyList();
        Collection<String> externalCommandNames = Collections.emptyList();
        ExternalSuggester externalSuggester;
        final List<String> sentTabRequests = new ArrayList<>();

        @Override
        public Collection<String> getPlayerNames() {
            return this.playerNames;
        }

        @Override
        public Collection<String> getExternalCommandNames() {
            return this.externalCommandNames;
        }

        @Override
        public CompletableFuture<Suggestions> getExternalCommandSuggestions(String command) {
            return this.externalSuggester == null ? null : this.externalSuggester.suggest(command);
        }

        @Override
        public void sendTabCompleteRequest(String command) {
            this.sentTabRequests.add(command);
        }

        @Override
        public void sendForcedSuggestions() {
        }
    }
}
