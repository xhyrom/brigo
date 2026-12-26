package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

public final class ObjectiveArgumentType extends BrigoArgumentType {
    private static final ObjectiveArgumentType INSTANCE = new ObjectiveArgumentType();

    private ObjectiveArgumentType() {
    }

    public static ObjectiveArgumentType objective() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();
        return ((ISuggestionProvider) source).getScoreboardObjectives();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        Object source = context.getSource();
        if (!(source instanceof ISuggestionProvider)) {
            return super.listSuggestions(context, builder);
        }

        ISuggestionProvider provider = (ISuggestionProvider) source;

        // The client only knows about objectives that have been synced (for
        // example, objectives currently displayed). Newly created objectives
        // exist only on the server until they are displayed, so ask the server
        // for the authoritative list and fall back to local data if needed.
        suggest(builder, provider.getScoreboardObjectives());
        Suggestions local = builder.build();

        CompletableFuture<Suggestions> remote = provider.getSuggestionsFromServer(
                (CommandContext<ISuggestionProvider>) (CommandContext<?>) context,
                builder
        );
        if (remote == null) {
            return CompletableFuture.completedFuture(local);
        }

        return remote.handle((suggestions, throwable) -> {
            if (throwable != null || suggestions == null || suggestions.isEmpty()) {
                return local;
            }
            return suggestions;
        });
    }
}
