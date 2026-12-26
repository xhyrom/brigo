package dev.xhyrom.brigo.command.argument;

import com.google.common.collect.Lists;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class ScoreHolderArgumentType extends BrigoArgumentType {
    private static final ScoreHolderArgumentType INSTANCE = new ScoreHolderArgumentType();

    private ScoreHolderArgumentType() {
    }

    public static ScoreHolderArgumentType scoreHolder() {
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
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();

        List<String> candidates = Lists.newArrayList();
        candidates.addAll(((ISuggestionProvider) source).getPlayerNames());
        candidates.addAll(Arrays.asList("@a", "@p", "@r", "@s", "@e", "*"));
        return candidates;
    }
}
