package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

public final class GameRuleValueArgumentType extends BrigoArgumentType {
    private static final GameRuleValueArgumentType INSTANCE = new GameRuleValueArgumentType();

    private GameRuleValueArgumentType() {
    }

    public static GameRuleValueArgumentType gameRuleValue() {
        return INSTANCE;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        Object source = context.getSource();
        String rule = findArgument(context, "rule", String.class);

        if (source instanceof SuggestionDataProvider && rule != null) {
            SuggestionDataProvider provider = (SuggestionDataProvider) source;
            if (provider.isBooleanGameRule(rule)) {
                suggest(builder, Arrays.asList("true", "false"));
                return builder.buildFuture();
            }
            if (source instanceof ISuggestionProvider) {
                CompletableFuture<Suggestions> remote = ((ISuggestionProvider) provider).getSuggestionsFromServer(
                        (CommandContext<ISuggestionProvider>) (CommandContext<?>) context,
                        builder
                );
                return remote == null ? builder.buildFuture() : remote;
            }
        }

        return builder.buildFuture();
    }
}
