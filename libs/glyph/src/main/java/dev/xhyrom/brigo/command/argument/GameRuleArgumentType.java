package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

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
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getGameRules();
        return values == null ? Collections.emptyList() : values;
    }
}
