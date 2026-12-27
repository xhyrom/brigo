package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class ParticleModeArgumentType extends BrigoArgumentType {
    private static final ParticleModeArgumentType INSTANCE = new ParticleModeArgumentType();
    private static final Collection<String> MODES = Arrays.asList("normal", "force");

    private ParticleModeArgumentType() {
    }

    public static ParticleModeArgumentType particleMode() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return MODES;
    }
}
