package dev.xhyrom.brigo.ornithe;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.xhyrom.brigo.lattice.ExternalCommandSuggestions;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrnitheCommandsTest {
    @Test
    void convertsSuggestionsToBrigadierFreeData() {
        StringRange range = StringRange.between(4, 6);
        Message tooltip = new Message() {
            @Override
            public String getString() {
                return "tooltip";
            }
        };
        Suggestions input = new Suggestions(range,
                Collections.singletonList(new Suggestion(range, "alpha", tooltip)));

        ExternalCommandSuggestions converted = OrnitheCommands.convert(input);

        assertEquals(4, converted.start);
        assertEquals(6, converted.end);
        assertEquals(1, converted.entries.size());
        assertEquals("alpha", converted.entries.get(0).text);
        assertEquals(4, converted.entries.get(0).start);
        assertEquals(6, converted.entries.get(0).end);
        assertEquals("tooltip", converted.entries.get(0).tooltip);
    }

    @Test
    void convertsMissingSuggestionsToEmptyData() {
        ExternalCommandSuggestions converted = OrnitheCommands.convert(null);

        assertEquals(0, converted.start);
        assertEquals(0, converted.end);
        assertEquals(0, converted.entries.size());
    }
}
