package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class CloneModeArgumentType extends BrigoArgumentType {
    private static final CloneModeArgumentType INSTANCE = new CloneModeArgumentType();
    private static final Collection<String> MODES = Arrays.asList("normal", "force", "move");

    private CloneModeArgumentType() {
    }

    public static CloneModeArgumentType cloneMode() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return MODES;
    }
}
