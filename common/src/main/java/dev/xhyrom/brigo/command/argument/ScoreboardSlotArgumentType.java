package dev.xhyrom.brigo.command.argument;

import net.minecraft.scoreboard.Scoreboard;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

public final class ScoreboardSlotArgumentType extends BrigoArgumentType {
    private static final ScoreboardSlotArgumentType INSTANCE = new ScoreboardSlotArgumentType();

    private ScoreboardSlotArgumentType() {
    }

    public static ScoreboardSlotArgumentType scoreboardSlot() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        try {
            String[] slots = Scoreboard.getDisplaySlotStrings();
            return slots == null ? Collections.emptyList() : Arrays.asList(slots);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }
}
