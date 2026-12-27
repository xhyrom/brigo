package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class LocateFeatureArgumentType extends BrigoArgumentType {
    private static final LocateFeatureArgumentType INSTANCE = new LocateFeatureArgumentType();
    private static final Collection<String> FEATURES = Arrays.asList(
            "Stronghold", "Monument", "Village", "Mansion",
            "EndCity", "Fortress", "Temple", "Mineshaft"
    );

    private LocateFeatureArgumentType() {
    }

    public static LocateFeatureArgumentType locateFeature() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return FEATURES;
    }
}
