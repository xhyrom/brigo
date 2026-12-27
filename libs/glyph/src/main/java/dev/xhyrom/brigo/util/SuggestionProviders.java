package dev.xhyrom.brigo.util;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Pure suggestion provider registry keyed by String IDs instead of Minecraft
 * resource locations.
 */
public class SuggestionProviders {
    private static final Map<String, SuggestionProvider<ISuggestionProvider>> REGISTRY = new HashMap<>();
    public static final String ASK_SERVER_ID = "minecraft:ask_server";
    public static final SuggestionProvider<ISuggestionProvider> ASK_SERVER;

    @SuppressWarnings("unchecked")
    public static <S extends ISuggestionProvider> SuggestionProvider<S> register(
            String id,
            SuggestionProvider<ISuggestionProvider> suggestionProvider
    ) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Suggestion provider id must not be empty");
        }
        if (REGISTRY.containsKey(id)) {
            throw new IllegalArgumentException("A command suggestion provider is already registered with the name " + id);
        }
        SuggestionProvider<ISuggestionProvider> wrapper = new Wrapper(id, suggestionProvider);
        // Store the wrapper, not the raw provider, so get(id) keeps its id and
        // tree payloads round-trip suggestion identities losslessly.
        REGISTRY.put(id, wrapper);
        return (SuggestionProvider<S>) wrapper;
    }

    public static SuggestionProvider<ISuggestionProvider> get(String id) {
        if (id == null) return ASK_SERVER;
        return REGISTRY.getOrDefault(id, ASK_SERVER);
    }

    public static String getId(SuggestionProvider<ISuggestionProvider> suggestionProvider) {
        return suggestionProvider instanceof Wrapper ? ((Wrapper) suggestionProvider).id : ASK_SERVER_ID;
    }

    public static SuggestionProvider<ISuggestionProvider> safelySwap(SuggestionProvider<ISuggestionProvider> suggestionProvider) {
        if (suggestionProvider == null) return ASK_SERVER;
        return suggestionProvider instanceof Wrapper ? suggestionProvider : ASK_SERVER;
    }

    @SuppressWarnings("unchecked")
    public static <S extends ISuggestionProvider> SuggestionProvider<S> askServer() {
        return (SuggestionProvider<S>) ASK_SERVER;
    }

    static {
        ASK_SERVER = register(ASK_SERVER_ID,
                (commandContext, suggestionsBuilder) ->
                        commandContext.getSource().getSuggestionsFromServer(commandContext, suggestionsBuilder));
    }

    public static class Wrapper implements SuggestionProvider<ISuggestionProvider> {
        private final SuggestionProvider<ISuggestionProvider> provider;
        private final String id;

        public Wrapper(String id, SuggestionProvider<ISuggestionProvider> provider) {
            this.provider = provider;
            this.id = id;
        }

        public String getId() {
            return this.id;
        }

        @Override
        public CompletableFuture<Suggestions> getSuggestions(CommandContext<ISuggestionProvider> commandContext,
                                                             SuggestionsBuilder suggestionsBuilder)
                throws CommandSyntaxException {
            return this.provider.getSuggestions(commandContext, suggestionsBuilder);
        }
    }
}
