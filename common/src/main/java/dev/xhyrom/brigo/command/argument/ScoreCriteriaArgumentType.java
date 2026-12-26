package dev.xhyrom.brigo.command.argument;

import net.minecraft.scoreboard.IScoreCriteria;

import java.util.Collection;
import java.util.Collections;

public final class ScoreCriteriaArgumentType extends BrigoArgumentType {
    private static final ScoreCriteriaArgumentType INSTANCE = new ScoreCriteriaArgumentType();

    private ScoreCriteriaArgumentType() {
    }

    public static ScoreCriteriaArgumentType scoreCriteria() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        try {
            return IScoreCriteria.INSTANCES.keySet();
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }
}
