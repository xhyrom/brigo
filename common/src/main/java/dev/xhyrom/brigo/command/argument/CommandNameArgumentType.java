package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.client.ISuggestionProvider;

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
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();
        return ((ISuggestionProvider) source).getCommandNames();
    }
}
