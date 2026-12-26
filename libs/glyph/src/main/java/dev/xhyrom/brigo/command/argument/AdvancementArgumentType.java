package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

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
}
