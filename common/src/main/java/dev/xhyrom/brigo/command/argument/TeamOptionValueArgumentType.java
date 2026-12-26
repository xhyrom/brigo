package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.text.TextFormatting;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class TeamOptionValueArgumentType extends BrigoArgumentType {
    private static final TeamOptionValueArgumentType INSTANCE = new TeamOptionValueArgumentType();

    private TeamOptionValueArgumentType() {
    }

    public static TeamOptionValueArgumentType teamOptionValue() {
        return INSTANCE;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        String option = findArgument(context, "option", String.class);
        suggest(builder, getValues(option));
        return builder.buildFuture();
    }

    private static Collection<String> getValues(String option) {
        if (option == null) return Collections.emptyList();

        String name = option.toLowerCase(Locale.ROOT);
        try {
            switch (name) {
                case "color":
                    return TextFormatting.getValidValues(true, false);
                case "friendlyfire":
                case "seefriendlyinvisibles":
                    return Arrays.asList("true", "false");
                case "nametagvisibility":
                case "deathmessagevisibility":
                    return Arrays.asList(Team.EnumVisible.getNames());
                case "collisionrule":
                    return Arrays.asList(Team.CollisionRule.getNames());
                default:
                    return Collections.emptyList();
            }
        } catch (Throwable t) {
            return Collections.emptyList();
        }
    }
}
