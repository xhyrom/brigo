package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class CloneMaskArgumentType extends BrigoArgumentType {
    private static final CloneMaskArgumentType INSTANCE = new CloneMaskArgumentType();
    private static final Collection<String> MODES = Arrays.asList("replace", "masked", "filtered");

    private CloneMaskArgumentType() {
    }

    public static CloneMaskArgumentType cloneMask() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return MODES;
    }
}
