package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class StatTypeArgumentType extends BrigoArgumentType {
    private static final StatTypeArgumentType INSTANCE = new StatTypeArgumentType();

    private StatTypeArgumentType() {
    }

    public static StatTypeArgumentType statType() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getStatTypes();
        return values == null ? Collections.emptyList() : values;
    }
}
