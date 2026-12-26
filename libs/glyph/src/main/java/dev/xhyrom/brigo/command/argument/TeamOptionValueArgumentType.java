package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

public final class TeamOptionValueArgumentType extends BrigoArgumentType {
    private static final TeamOptionValueArgumentType INSTANCE = new TeamOptionValueArgumentType();

    private TeamOptionValueArgumentType() {
    }

    public static TeamOptionValueArgumentType teamOptionValue() {
        return INSTANCE;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        Object source = context.getSource();
        String option = findArgument(context, "option", String.class);

        if (source instanceof SuggestionDataProvider && option != null) {
            Collection<String> values =
                    ((SuggestionDataProvider) source).getTeamOptionValues(option);
            suggest(builder, values == null ? Collections.emptyList() : values);
        }
        return builder.buildFuture();
    }
}
