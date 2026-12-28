package dev.xhyrom.brigo.lattice;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Helpers for adapting loader-specific client command suggestions to
 * Brigadier's suggestion format.
 */
public final class ExternalSuggestions {
    private ExternalSuggestions() {
    }

    /**
     * Returns the root command literal of a chat input such as {@code "/sk foo"}
     * or {@code "sk"}, or an empty string when no command is present.
     */
    public static String rootCommand(String command) {
        return ExternalCommandSuggestions.rootCommand(command);
    }

    /**
     * Converts legacy last-word completions into a Brigadier suggestion result
     * whose range covers the current word of {@code command}.
     */
    public static CompletableFuture<Suggestions> fromLegacy(String command, Collection<?> matches) {
        String input = command == null ? "" : command;
        int lastWordStart = input.lastIndexOf(' ') + 1;
        StringRange range = StringRange.between(lastWordStart, input.length());

        List<Suggestion> suggestions = new ArrayList<>();
        if (matches != null) {
            for (Object match : matches) {
                if (!(match instanceof String)) continue;
                String text = (String) match;
                if (text.isEmpty()) continue;
                suggestions.add(new Suggestion(range, text));
            }
        }
        return CompletableFuture.completedFuture(new Suggestions(range, suggestions));
    }

    /**
     * Converts loader-neutral suggestion data into a Brigadier result.
     */
    public static Suggestions fromCommandSuggestions(ExternalCommandSuggestions data) {
        if (data == null) {
            return new Suggestions(StringRange.at(0), Collections.emptyList());
        }

        StringRange fallbackRange = StringRange.between(data.start, data.end);
        List<Suggestion> suggestions = new ArrayList<>();
        for (ExternalCommandSuggestions.Entry entry : data.entries) {
            if (entry == null || entry.text == null) continue;
            StringRange range = StringRange.between(entry.start, entry.end);
            suggestions.add(new Suggestion(range, entry.text, tooltip(entry.tooltip)));
        }
        return new Suggestions(fallbackRange, suggestions);
    }

    private static Message tooltip(String text) {
        if (text == null) return null;
        return new Message() {
            @Override
            public String getString() {
                return text;
            }
        };
    }
}
