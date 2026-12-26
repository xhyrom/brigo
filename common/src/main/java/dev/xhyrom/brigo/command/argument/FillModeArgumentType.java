package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class FillModeArgumentType extends BrigoArgumentType {
    private static final FillModeArgumentType INSTANCE = new FillModeArgumentType();
    private static final Collection<String> MODES = Arrays.asList(
            "replace", "destroy", "keep", "hollow", "outline"
    );

    private FillModeArgumentType() {
    }

    public static FillModeArgumentType fillMode() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return MODES;
    }
}
