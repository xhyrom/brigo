package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Base class for legacy Minecraft command arguments. These arguments are only
 * used for client-side parsing, highlighting and suggestions; executing a
 * command still goes through the server's normal command handler.
 */
public abstract class BrigoArgumentType implements ArgumentType<String> {
    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();

        while (reader.canRead() && !Character.isWhitespace(reader.peek())) {
            reader.skip();
        }

        return reader.getString().substring(start, reader.getCursor());
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        suggest(builder, getCandidates(context.getSource()));
        return builder.buildFuture();
    }

    protected Collection<String> getCandidates(Object source) {
        return Collections.emptyList();
    }

    @Nullable
    @SuppressWarnings("unchecked")
    protected static <T> T findArgument(CommandContext<?> context, String name, Class<T> type) {
        CommandContext<?> current = context;
        while (current != null) {
            try {
                Object argument = current.getArgument(name, Object.class);
                if (type.isInstance(argument)) {
                    return (T) argument;
                }
            } catch (IllegalArgumentException ignored) {
            }
            current = current.getChild();
        }
        return null;
    }

    protected static void suggest(SuggestionsBuilder builder, Collection<String> candidates) {
        if (candidates == null || candidates.isEmpty()) return;

        String remaining = builder.getRemainingLowerCase();
        Set<String> seen = new HashSet<>();

        for (String candidate : candidates) {
            if (candidate == null || candidate.isEmpty()) continue;
            if (!matches(candidate, remaining)) continue;
            if (!seen.add(candidate.toLowerCase(Locale.ROOT))) continue;

            builder.suggest(candidate);
        }
    }

    protected static boolean matches(String candidate, String remainingLower) {
        String lower = candidate.toLowerCase(Locale.ROOT);
        if (lower.startsWith(remainingLower)) return true;

        // Allow matching "stone" against "minecraft:stone" when no namespace was typed.
        if (remainingLower.indexOf(':') == -1) {
            int colon = lower.indexOf(':');
            return colon >= 0 && lower.substring(colon + 1).startsWith(remainingLower);
        }

        return false;
    }
}
