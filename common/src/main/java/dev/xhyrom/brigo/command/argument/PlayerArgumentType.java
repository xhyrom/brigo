package dev.xhyrom.brigo.command.argument;

import com.google.common.collect.Lists;
import dev.xhyrom.brigo.client.ISuggestionProvider;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class PlayerArgumentType extends BrigoArgumentType {
    private static final PlayerArgumentType INSTANCE = new PlayerArgumentType();

    private PlayerArgumentType() {
    }

    public static PlayerArgumentType player() {
        return INSTANCE;
    }

    @Override
    protected Collection<String> getCandidates(Object source) {
        if (!(source instanceof ISuggestionProvider)) {
            return Collections.emptyList();
        }

        List<String> candidates = Lists.newArrayList();
        candidates.addAll(((ISuggestionProvider) source).getPlayerNames());
        candidates.addAll(Arrays.asList("@a", "@p", "@r", "@s"));
        return candidates;
    }
}
