package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrnitheCommandsTest {
    @Test
    void extractsRootLiteralNamesFromDispatcher() {
        CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        dispatcher.register(LiteralArgumentBuilder.literal("sk"));
        dispatcher.register(LiteralArgumentBuilder.literal("other"));

        Set<String> names = new LinkedHashSet<>();
        OrnitheCommands.collectRootLiterals(dispatcher, null, names);

        assertEquals(new LinkedHashSet<>(Arrays.asList("sk", "other")), names);
    }

    @Test
    void filtersCommandsByPermissionPredicate() {
        CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        dispatcher.register(LiteralArgumentBuilder.literal("public").executes(context -> 0));
        dispatcher.register(LiteralArgumentBuilder.<Object>literal("admin")
                .requires(source -> source instanceof AdminSource)
                .executes(context -> 0));

        Set<String> names = new LinkedHashSet<>();
        OrnitheCommands.collectRootLiterals(dispatcher, new PlayerSource(), names);

        assertEquals(Collections.singleton("public"), names);
    }

    @Test
    void readsConnectionMergedDispatcher() {
        CommandDispatcher<Object> dispatcher = new CommandDispatcher<>();
        dispatcher.register(LiteralArgumentBuilder.literal("servercmd"));

        assertTrue(OrnitheCommands.clientCommandNames(new FakeConnection(dispatcher))
                .contains("servercmd"));
    }

    public static final class FakeConnection {
        private final CommandDispatcher<Object> dispatcher;

        FakeConnection(CommandDispatcher<Object> dispatcher) {
            this.dispatcher = dispatcher;
        }

        public CommandDispatcher<Object> getCommands() {
            return this.dispatcher;
        }
    }

    @Test
    void convertsOslSuggestionsReflectively() {
        StringRange range = StringRange.between(4, 6);
        Message tooltip = new Message() {
            @Override
            public String getString() {
                return "tooltip";
            }
        };
        Suggestions input = new Suggestions(range,
                Collections.singletonList(new Suggestion(range, "alpha", tooltip)));

        Suggestions converted = OrnitheCommands.convertSuggestions(input);

        assertEquals(range, converted.getRange());
        assertEquals(1, converted.getList().size());
        assertEquals("alpha", converted.getList().get(0).getText());
        assertEquals(range, converted.getList().get(0).getRange());
        assertEquals("tooltip", converted.getList().get(0).getTooltip().getString());
    }

    @Test
    void degradesWhenOslCommandsIsAbsent() {
        assertTrue(OrnitheCommands.clientCommandNames(new Object()).isEmpty());
        assertTrue(OrnitheCommands.clientCommandNames(null).isEmpty());
        assertTrue(OrnitheCommands.serverCommandNames(new Object()).isEmpty());
        assertNull(OrnitheCommands.clientCommandSuggestions(new Object(), "/sk "));
    }

    private static class PlayerSource {
    }

    private static final class AdminSource extends PlayerSource {
    }
}
