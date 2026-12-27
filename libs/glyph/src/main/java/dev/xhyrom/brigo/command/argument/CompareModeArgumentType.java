package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class CompareModeArgumentType extends BrigoArgumentType {
    private static final CompareModeArgumentType INSTANCE = new CompareModeArgumentType();
    private static final Collection<String> MODES = Arrays.asList("masked", "all");

    private CompareModeArgumentType() {
    }

    public static CompareModeArgumentType compareMode() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return MODES;
    }
}
