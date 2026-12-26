package dev.xhyrom.brigo.glyph;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Pure suggestion provider used by the client command dispatcher.
 */
public interface ISuggestionProvider extends SuggestionDataProvider {
    CompletableFuture<Suggestions> getSuggestionsFromServer(CommandContext<ISuggestionProvider> context,
                                                           SuggestionsBuilder suggestionsBuilder);

    CompletableFuture<Suggestions> getSuggestionsFromServer();

    static CompletableFuture<Suggestions> suggest(Iterable<String> iterable, SuggestionsBuilder suggestionsBuilder) {
        if (iterable == null) {
            return suggestionsBuilder.buildFuture();
        }

        String string = suggestionsBuilder.getRemaining().toLowerCase(Locale.ROOT);

        for (String candidate : iterable) {
            if (candidate == null) continue;
            if (candidate.toLowerCase(Locale.ROOT).startsWith(string)) {
                suggestionsBuilder.suggest(candidate);
            }
        }

        return suggestionsBuilder.buildFuture();
    }
}
