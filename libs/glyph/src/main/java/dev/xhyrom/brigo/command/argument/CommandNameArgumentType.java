package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class CommandNameArgumentType extends BrigoArgumentType {
    private static final CommandNameArgumentType INSTANCE = new CommandNameArgumentType();

    private CommandNameArgumentType() {
    }

    public static CommandNameArgumentType command() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        Collection<String> values = ((SuggestionDataProvider) source).getCommandNames();
        return values == null ? Collections.emptyList() : values;
    }
}
