package dev.xhyrom.brigo.command.argument;

import java.util.Arrays;
import java.util.Collection;

public final class TeamOptionArgumentType extends BrigoArgumentType {
    private static final TeamOptionArgumentType INSTANCE = new TeamOptionArgumentType();
    private static final Collection<String> OPTIONS = Arrays.asList(
            "color", "friendlyfire", "seeFriendlyInvisibles",
            "nametagVisibility", "deathMessageVisibility", "collisionRule"
    );

    private TeamOptionArgumentType() {
    }

    public static TeamOptionArgumentType teamOption() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        return OPTIONS;
    }
}
