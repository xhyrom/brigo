package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.client.ISuggestionProvider;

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
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();
        return ((ISuggestionProvider) source).getScoreboardTeams();
    }
}
