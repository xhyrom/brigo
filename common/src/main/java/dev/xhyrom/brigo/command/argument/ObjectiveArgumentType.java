package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Collection;
import java.util.Collections;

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
}
