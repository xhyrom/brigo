package dev.xhyrom.brigo.command.argument;

import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Collection;
import java.util.Collections;

public final class ParticleArgumentType extends BrigoArgumentType {
    private static final ParticleArgumentType INSTANCE = new ParticleArgumentType();

    private ParticleArgumentType() {
    }

    public static ParticleArgumentType particle() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof SuggestionDataProvider)) return Collections.emptyList();
        try {
            Collection<String> values =
                    ((SuggestionDataProvider) source).getRegistryValues(RegistryKind.PARTICLE);
            return values == null ? Collections.emptyList() : values;
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
