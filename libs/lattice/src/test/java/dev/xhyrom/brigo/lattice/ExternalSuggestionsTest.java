package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExternalSuggestionsTest {
    @Test
    void extractsRootCommand() {
        assertEquals("sk", ExternalSuggestions.rootCommand("/sk foo"));
        assertEquals("sk", ExternalSuggestions.rootCommand("sk"));
        assertEquals("", ExternalSuggestions.rootCommand("/"));
        assertEquals("", ExternalSuggestions.rootCommand(""));
        assertEquals("", ExternalSuggestions.rootCommand(null));
    }

    @Test
    void buildsLegacyLastWordSuggestions() {
        Suggestions result = ExternalSuggestions.fromLegacy("/sk al",
                Arrays.asList("alpha", null, "", 42)).join();

        StringRange range = StringRange.between(4, 6);
        assertEquals(range, result.getRange());
        assertEquals(1, result.getList().size());
        assertEquals(range, result.getList().get(0).getRange());
        assertEquals("alpha", result.getList().get(0).getText());
    }

    @Test
    void convertsLoaderNeutralSuggestions() {
        ExternalCommandSuggestions data = new ExternalCommandSuggestions(4, 6, Arrays.asList(
                new ExternalCommandSuggestions.Entry(4, 6, "alpha", "tooltip"),
                new ExternalCommandSuggestions.Entry(4, 6, "beta", null)
        ));

        Suggestions converted = ExternalSuggestions.fromCommandSuggestions(data);

        assertEquals(StringRange.between(4, 6), converted.getRange());
        assertEquals(2, converted.getList().size());
        Suggestion first = converted.getList().get(0);
        assertEquals("alpha", first.getText());
        assertEquals(StringRange.between(4, 6), first.getRange());
        assertEquals("tooltip", first.getTooltip().getString());
        assertEquals("beta", converted.getList().get(1).getText());
    }

    @Test
    void extractsCommandNamesFromMap() {
        Map<Object, Object> commands = new java.util.LinkedHashMap<>();
        commands.put("sk", "cmd");
        commands.put("", "empty");
        commands.put(42, "number");

        assertEquals(Collections.singleton("sk"),
                ExternalSuggestions.commandNames(commands));
        assertTrue(ExternalSuggestions.commandNames(null).isEmpty());
    }

    @Test
    void buildsLegacySuggestionsOnlyForKnownCommands() {
        Map<String, Object> commands = Collections.singletonMap("sk", new Object());

        Suggestions result = ExternalSuggestions.fromLegacyCommand("/sk al", commands,
                input -> {
                    assertEquals("sk al", input);
                    return Collections.singletonList("alpha");
                }).join();
        assertEquals(Collections.singletonList("alpha"),
                Collections.singletonList(result.getList().get(0).getText()));

        assertNull(ExternalSuggestions.fromLegacyCommand("/other al", commands,
                input -> Collections.singletonList("nope")));
        assertNull(ExternalSuggestions.fromLegacyCommand("/sk al", commands,
                input -> {
                    throw new IllegalStateException("boom");
                }));
    }

    @Test
    void emptyLegacyMatchesStillCompleteWithRange() {
        Suggestions result = ExternalSuggestions.fromLegacy("/sk ", Collections.emptyList()).join();

        assertEquals(StringRange.between(4, 4), result.getRange());
        assertTrue(result.getList().isEmpty());
    }
}
