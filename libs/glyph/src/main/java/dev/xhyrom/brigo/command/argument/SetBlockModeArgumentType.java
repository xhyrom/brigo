package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class SetBlockModeArgumentType extends BrigoArgumentType {
    private static final SetBlockModeArgumentType INSTANCE = new SetBlockModeArgumentType();
    private static final Collection<String> MODES = Arrays.asList("replace", "destroy", "keep");

    private SetBlockModeArgumentType() {
    }

    public static SetBlockModeArgumentType setBlockMode() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return MODES;
    }
}
