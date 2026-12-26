package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class ScoreCriteriaArgumentType extends BrigoArgumentType {
    private static final ScoreCriteriaArgumentType INSTANCE = new ScoreCriteriaArgumentType();

    private ScoreCriteriaArgumentType() {
    }

    public static ScoreCriteriaArgumentType scoreCriteria() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getScoreCriteria();
        return values == null ? Collections.emptyList() : values;
    }
}
