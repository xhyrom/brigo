package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class EntityArgumentType extends BrigoArgumentType {
    private static final EntityArgumentType INSTANCE = new EntityArgumentType();

    private EntityArgumentType() {
    }

    public static EntityArgumentType entity() {
        return INSTANCE;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        if (EntitySelectorSuggestions.suggest(context, builder, true)) {
            return builder.buildFuture();
        }
        return super.listSuggestions(context, builder);
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) {
            return Collections.emptyList();
        }

        List<String> candidates = new ArrayList<>();
        Collection<String> players = ((SuggestionDataProvider) source).getPlayerNames();
        if (players != null) {
            candidates.addAll(players);
        }
        candidates.addAll(Arrays.asList("@a", "@p", "@r", "@s", "@e"));
        return candidates;
    }
}
