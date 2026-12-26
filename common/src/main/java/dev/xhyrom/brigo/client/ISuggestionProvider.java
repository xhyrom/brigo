package dev.xhyrom.brigo.client;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.util.math.BlockPos;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public interface ISuggestionProvider {
    Collection<String> getPlayerNames();

    default Collection<String> getScoreboardObjectives() {
        return Collections.emptyList();
    }

    default Collection<String> getScoreboardTeams() {
        return Collections.emptyList();
    }

    default Collection<String> getRecipes() {
        return Collections.emptyList();
    }

    default Collection<String> getAdvancements() {
        return Collections.emptyList();
    }

    default Collection<String> getCommandNames() {
        return Collections.emptyList();
    }

    default Collection<String> getGameRules() {
        return Collections.emptyList();
    }

    default boolean isBooleanGameRule(String rule) {
        return false;
    }

    default BlockPos getTargetedBlockPos() {
        return null;
    }

    CompletableFuture<Suggestions> getSuggestionsFromServer(CommandContext<ISuggestionProvider> context, SuggestionsBuilder suggestionsBuilder);
    CompletableFuture<Suggestions> getSuggestionsFromServer();

    static CompletableFuture<Suggestions> suggest(Iterable<String> iterable, SuggestionsBuilder suggestionsBuilder) {
        String string = suggestionsBuilder.getRemaining().toLowerCase(Locale.ROOT);

        for(String string2 : iterable) {
            if (string2.toLowerCase(Locale.ROOT).startsWith(string)) {
                suggestionsBuilder.suggest(string2);
            }
        }

        return suggestionsBuilder.buildFuture();
    }
}
