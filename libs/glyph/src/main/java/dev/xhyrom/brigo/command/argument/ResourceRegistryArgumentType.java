package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public abstract class ResourceRegistryArgumentType extends BrigoArgumentType {
    protected abstract RegistryKind getRegistryKind();

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) {
            return Collections.emptyList();
        }

        try {
            Collection<String> values =
                    ((SuggestionDataProvider) source).getRegistryValues(getRegistryKind());
            if (values == null) return Collections.emptyList();
            return values;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
