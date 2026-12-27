package dev.xhyrom.brigo.command.argument;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.xhyrom.brigo.glyph.RegistryKind;
import dev.xhyrom.brigo.glyph.SuggestionDataProvider;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight suggestions for legacy Minecraft entity selector syntax
 * (e.g. @e[type=zombie]). The supported options and shorthands can be
 * narrowed by the version's {@link SuggestionDataProvider}.
 */
final class EntitySelectorSuggestions {
    private static final List<String> OPTIONS = Arrays.asList(
            "x", "y", "z", "r", "rm", "rx", "rxm", "ry", "rym",
            "dx", "dy", "dz", "l", "lm", "c", "m", "team", "name", "type", "tag"
    );
    // @s was only added to EntitySelector in 1.12.
    private static final Collection<String> SHORTHANDS = Arrays.asList(
            "@a", "@p", "@r", "@e"
    );
    private static final Collection<String> GAMEMODES = Arrays.asList(
            "survival", "creative", "adventure", "spectator"
    );

    private EntitySelectorSuggestions() {
    }

    static Collection<String> supportedShorthands(Object source) {
        if (source instanceof SuggestionDataProvider) {
            Collection<String> values =
                    ((SuggestionDataProvider) source).getEntitySelectorShorthands();
            if (values != null && !values.isEmpty()) {
                return values;
            }
        }
        return SHORTHANDS;
    }

    private static Collection<String> supportedOptions(Object source) {
        if (source instanceof SuggestionDataProvider) {
            Collection<String> values =
                    ((SuggestionDataProvider) source).getEntitySelectorOptions();
            if (values != null && !values.isEmpty()) {
                return values;
            }
        }
        return OPTIONS;
    }

    private static Collection<String> supportedGameModes(Object source) {
        if (source instanceof SuggestionDataProvider) {
            Collection<String> values =
                    ((SuggestionDataProvider) source).getEntitySelectorGameModes();
            if (values != null && !values.isEmpty()) {
                return values;
            }
        }
        return GAMEMODES;
    }

    static boolean suggest(CommandContext<?> context, SuggestionsBuilder builder, boolean allowEntities) {
        String remaining = builder.getRemaining();
        if (remaining == null || !remaining.startsWith("@")) {
            return false;
        }

        Object source = context.getSource();
        int bracket = remaining.indexOf('[');
        if (bracket < 0) {
            if (isCompleteSelector(remaining, allowEntities, source)) {
                builder.suggest(remaining + "[");
                return true;
            }
            return false;
        }

        String selector = remaining.substring(0, bracket);
        if (!isCompleteSelector(selector, allowEntities, source)) {
            return false;
        }

        if (remaining.indexOf(']', bracket) >= 0) {
            return true;
        }

        String options = remaining.substring(bracket + 1);
        int lastComma = options.lastIndexOf(',');
        String base = selector + "[" + (lastComma >= 0 ? options.substring(0, lastComma + 1) : "");
        String current = lastComma >= 0 ? options.substring(lastComma + 1) : options;

        int equals = current.indexOf('=');
        if (equals >= 0) {
            String key = current.substring(0, equals);
            String valuePrefix = current.substring(equals + 1);
            boolean inverted = valuePrefix.startsWith("!");
            String search = (inverted ? valuePrefix.substring(1) : valuePrefix).toLowerCase(Locale.ROOT);

            Collection<String> values = getValues(key, source);
            if (values != null) {
                boolean exact = false;
                for (String candidate : values) {
                    if (candidate == null || candidate.isEmpty()) continue;
                    if (!BrigoArgumentType.matches(candidate, search)) continue;

                    String fullValue = (inverted ? "!" : "") + candidate;
                    String full = base + current.substring(0, equals + 1) + fullValue;
                    builder.suggest(full);

                    if (candidate.toLowerCase(Locale.ROOT).equals(search)) {
                        exact = true;
                    }
                }

                if (exact) {
                    String fullCurrent = base + current;
                    builder.suggest(fullCurrent + ",");
                    builder.suggest(fullCurrent + "]");
                }
            }
            return true;
        }

        String typed = current.toLowerCase(Locale.ROOT);
        if (typed.isEmpty() && base.endsWith("[")) {
            builder.suggest(base + "]");
        }

        for (String option : supportedOptions(source)) {
            if (option.startsWith(typed)) {
                builder.suggest(base + option + "=");
            }
        }
        return true;
    }

    private static Collection<String> getValues(String key, Object source) {
        switch (key.toLowerCase(Locale.ROOT)) {
            case "type":
                if (source instanceof SuggestionDataProvider) {
                    Collection<String> values =
                            ((SuggestionDataProvider) source).getRegistryValues(RegistryKind.ENTITY);
                    return values == null ? Collections.emptyList() : values;
                }
                return Collections.emptyList();
            case "name":
                if (source instanceof SuggestionDataProvider) {
                    Collection<String> values = ((SuggestionDataProvider) source).getPlayerNames();
                    return values == null ? Collections.emptyList() : values;
                }
                return Collections.emptyList();
            case "team":
                if (source instanceof SuggestionDataProvider) {
                    Collection<String> values = ((SuggestionDataProvider) source).getScoreboardTeams();
                    return values == null ? Collections.emptyList() : values;
                }
                return Collections.emptyList();
            case "m":
                return supportedGameModes(source);
            default:
                return null;
        }
    }

    private static boolean isCompleteSelector(String selector, boolean allowEntities, Object source) {
        if (selector == null || selector.length() != 2 || selector.charAt(0) != '@') {
            return false;
        }

        char kind = selector.charAt(1);
        if (kind == 'e' && !allowEntities) {
            return false;
        }

        for (String shorthand : supportedShorthands(source)) {
            if (shorthand != null && shorthand.equalsIgnoreCase(selector)) {
                return true;
            }
        }
        return false;
    }
}
