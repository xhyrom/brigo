package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

public final class AdvancementArgumentType extends BrigoArgumentType {
    private static final AdvancementArgumentType INSTANCE = new AdvancementArgumentType();

    private AdvancementArgumentType() {
    }

    public static AdvancementArgumentType advancement() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getAdvancements();
        return values == null ? Collections.emptyList() : values;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        Object source = context.getSource();
        suggest(builder, getCandidates(source));
        Suggestions local = builder.build();

        if (!local.isEmpty() || !(source instanceof ISuggestionProvider)) {
            return CompletableFuture.completedFuture(local);
        }

        ISuggestionProvider provider = (ISuggestionProvider) source;

        // Minecraft 1.7.10-1.11.2 have no client-side advancement registry;
        // /achievement names are only known by the server, so ask it when
        // local candidates are empty.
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
