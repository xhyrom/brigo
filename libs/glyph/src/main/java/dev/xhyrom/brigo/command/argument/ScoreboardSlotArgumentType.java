package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class ScoreboardSlotArgumentType extends BrigoArgumentType {
    private static final ScoreboardSlotArgumentType INSTANCE = new ScoreboardSlotArgumentType();

    private ScoreboardSlotArgumentType() {
    }

    public static ScoreboardSlotArgumentType scoreboardSlot() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getScoreboardDisplaySlots();
        return values == null ? Collections.emptyList() : values;
    }
}
