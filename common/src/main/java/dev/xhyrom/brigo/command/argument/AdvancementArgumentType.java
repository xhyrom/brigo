package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Collection;
import java.util.Collections;

public final class AdvancementArgumentType extends BrigoArgumentType {
    private static final AdvancementArgumentType INSTANCE = new AdvancementArgumentType();

    private AdvancementArgumentType() {
    }

    public static AdvancementArgumentType advancement() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof ISuggestionProvider)) return Collections.emptyList();
        return ((ISuggestionProvider) source).getAdvancements();
    }
}
