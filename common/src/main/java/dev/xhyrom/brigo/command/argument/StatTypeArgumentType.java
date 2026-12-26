package dev.xhyrom.brigo.command.argument;

import net.minecraft.command.CommandResultStats;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

public final class StatTypeArgumentType extends BrigoArgumentType {
    private static final StatTypeArgumentType INSTANCE = new StatTypeArgumentType();

    private StatTypeArgumentType() {
    }

    public static StatTypeArgumentType statType() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        try {
            String[] names = CommandResultStats.Type.getTypeNames();
            return names == null ? Collections.emptyList() : Arrays.asList(names);
        } catch (Throwable ignored) {
            return Collections.emptyList();
        }
    }
}
