package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Collection;
import java.util.Collections;

public final class GameRuleArgumentType extends BrigoArgumentType {
    private static final GameRuleArgumentType INSTANCE = new GameRuleArgumentType();

    private GameRuleArgumentType() {
    }

    public static GameRuleArgumentType gameRule() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();
        return ((ISuggestionProvider) source).getGameRules();
    }
}
