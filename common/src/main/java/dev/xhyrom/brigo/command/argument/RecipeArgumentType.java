package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Collection;
import java.util.Collections;

public final class RecipeArgumentType extends BrigoArgumentType {
    private static final RecipeArgumentType INSTANCE = new RecipeArgumentType();

    private RecipeArgumentType() {
    }

    public static RecipeArgumentType recipe() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();
        return ((ISuggestionProvider) source).getRecipes();
    }
}
