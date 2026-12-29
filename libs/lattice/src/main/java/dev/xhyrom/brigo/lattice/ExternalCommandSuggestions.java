package dev.xhyrom.brigo.lattice;

import java.util.Collections;
import java.util.List;

/**
 * Loader-neutral suggestion data returned by loader-specific command adapters.
 *
 * <p>Contains no Brigadier types so it can cross the shading boundary between
 * an unrelocated loader API and Brigo's relocated Brigadier without reflection.
 * </p>
 */
public final class ExternalCommandSuggestions {
    public final int start;
    public final int end;
    public final List<Entry> entries;

    public ExternalCommandSuggestions(int start, int end, List<Entry> entries) {
        this.start = start;
        this.end = end;
        this.entries = entries == null ? Collections.emptyList() : entries;
    }

    /**
     * Returns the root command literal of a chat input such as {@code "/sk foo"}
     * or {@code "sk"}, or an empty string when no command is present.
     */
    public static String rootCommand(String command) {
        if (command == null) return "";

        int index = 0;
        while (index < command.length() && Character.isWhitespace(command.charAt(index))) {
            index++;
        }
        if (index < command.length() && command.charAt(index) == '/') {
            index++;
        }
        int start = index;
        while (index < command.length() && !Character.isWhitespace(command.charAt(index))) {
            index++;
        }
        return command.substring(start, index);
    }

    public static final class Entry {
        public final int start;
        public final int end;
        public final String text;
        public final String tooltip;

        public Entry(int start, int end, String text, String tooltip) {
            this.start = start;
            this.end = end;
            this.text = text;
            this.tooltip = tooltip;
        }
    }
}
