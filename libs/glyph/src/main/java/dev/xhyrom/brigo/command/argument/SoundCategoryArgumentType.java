package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class SoundCategoryArgumentType extends BrigoArgumentType {
    private static final SoundCategoryArgumentType INSTANCE = new SoundCategoryArgumentType();

    private SoundCategoryArgumentType() {
    }

    public static SoundCategoryArgumentType soundCategory() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getSoundCategories();
        return values == null ? Collections.emptyList() : values;
    }
}
