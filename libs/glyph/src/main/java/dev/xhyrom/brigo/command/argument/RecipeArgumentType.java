package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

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
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getRecipes();
        return values == null ? Collections.emptyList() : values;
    }
}
