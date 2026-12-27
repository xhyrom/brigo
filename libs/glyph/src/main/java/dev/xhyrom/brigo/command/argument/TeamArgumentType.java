package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class TeamArgumentType extends BrigoArgumentType {
    private static final TeamArgumentType INSTANCE = new TeamArgumentType();

    private TeamArgumentType() {
    }

    public static TeamArgumentType team() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getScoreboardTeams();
        return values == null ? Collections.emptyList() : values;
    }
}
