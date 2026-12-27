package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class ScoreboardOperationArgumentType extends BrigoArgumentType {
    private static final ScoreboardOperationArgumentType INSTANCE = new ScoreboardOperationArgumentType();
    private static final Collection<String> OPERATIONS = Arrays.asList(
            "=", "+=", "-=", "*=", "/=", "%=", "><", "<", ">"
    );

    private ScoreboardOperationArgumentType() {
    }

    public static ScoreboardOperationArgumentType operation() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return OPERATIONS;
    }
}
