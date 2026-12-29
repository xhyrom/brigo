package dev.xhyrom.brigo.lattice.ui;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.context.ParsedArgument;
import com.mojang.brigadier.context.SuggestionContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.xhyrom.brigo.glyph.ISuggestionProvider;
import dev.xhyrom.brigo.lattice.BrigoRuntime;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure port of the legacy {@code CommandSuggestions} chat suggestion state:
 * suggestion filtering/ordering, usage and parse-error hints, ghost preview,
 * selection, scrolling and mouse/keyboard handling, with every
 * {@code GuiTextField}/{@code FontRenderer}/{@code Gui}/{@code Minecraft} call
 * mapped through {@link SuggestionUiAdapter}.
 *
 * <p>The session is state only — adapters render it. The dispatcher and
 * suggestion provider come from {@link BrigoRuntime}.</p>
 */
public class SuggestionSession {
    /** Chat key codes (LWJGL 2 values); version adapters map real key events. */
    public static final int KEY_ESCAPE = 1;
    public static final int KEY_TAB = 15;
    public static final int KEY_UP = 200;
    public static final int KEY_DOWN = 208;

    // Rendering-neutral formatting tokens. The adapter's text formatter/string
    // drawing interprets them.
    private static final String GRAY = "\u00A77";
    private static final String RED = "\u00A7c";
    private static final String[] ARGUMENT_COLORS = {
            "\u00A7b", "\u00A7e", "\u00A7a", "\u00A7d", "\u00A76"
    };

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("(\\s+)");

    private final SuggestionUiAdapter ui;
    private final CommandSuggestionsConfig config;

    private final List<String> commandUsage = new ArrayList<>();
    private int commandUsagePosition;
    private int commandUsageWidth;

    private boolean allowSuggestions;
    private boolean keepSuggestions;
    private boolean forceShowSuggestions;

    private ParseResults<ISuggestionProvider> currentParse;
    private CompletableFuture<Suggestions> pendingSuggestions;
    private SuggestionsList suggestions;
    private CommandDispatcher<ISuggestionProvider> lastDispatcher;

    public SuggestionSession(SuggestionUiAdapter ui, CommandSuggestionsConfig config) {
        this.ui = Objects.requireNonNull(ui, "ui");
        this.config = Objects.requireNonNull(config, "config");

        this.ui.setTextFormatter(this::formatCommandText);
    }

    public static class CommandSuggestionsConfig {
        public final boolean commandsOnly;
        public final boolean onlyShowIfCursorPastError;
        public final int lineStartOffset;
        public final int suggestionLineLimit;
        public final boolean anchorToBottom;
        public final int fillColor;

        public CommandSuggestionsConfig(boolean commandsOnly, boolean onlyShowIfCursorPastError,
                                        int lineStartOffset, int suggestionLineLimit,
                                        boolean anchorToBottom, int fillColor) {
            this.commandsOnly = commandsOnly;
            this.onlyShowIfCursorPastError = onlyShowIfCursorPastError;
            this.lineStartOffset = lineStartOffset;
            this.suggestionLineLimit = suggestionLineLimit;
            this.anchorToBottom = anchorToBottom;
            this.fillColor = fillColor;
        }
    }

    public void allowSuggestions(boolean allow) {
        this.allowSuggestions = allow;
        if (!allow) {
            this.suggestions = null;
            this.ui.setGhostSuggestion(null);
        }
    }

    public boolean handleKeyPress(int keyCode) {
        if (this.suggestions != null && this.suggestions.handleKeyPress(keyCode)) {
            return true;
        } else if (keyCode == KEY_TAB) {
            // Refresh before showing: the server may have sent a new command tree
            // or updated tab-complete results since the last keystroke.
            this.forceShowSuggestions = true;
            this.updateCommandInfo();
            if (this.pendingSuggestions != null && this.pendingSuggestions.isDone()) {
                this.showSuggestions();
                this.forceShowSuggestions = false;
            }
            return true;
        }

        return false;
    }

    public boolean handleMouseScroll(double delta) {
        if (this.suggestions == null || delta == 0.0D) {
            return false;
        }

        return this.suggestions.handleMouseScroll(clamp(delta, -1.0D, 1.0D));
    }

    public boolean handleMouseClick(double mouseX, double mouseY, int button) {
        if (this.suggestions == null) {
            return false;
        }

        if (this.suggestions.handleMouseClick((int) mouseX, (int) mouseY, button)) {
            return true;
        }

        // Clicking anywhere outside the suggestion list closes it and lets the
        // click continue to the chat screen (for example to move the cursor).
        this.suggestions.hide();
        return false;
    }

    public void showSuggestions() {
        if (this.pendingSuggestions == null || !this.pendingSuggestions.isDone()) {
            return;
        }

        Suggestions suggestions;
        try {
            suggestions = this.pendingSuggestions.join();
        } catch (Exception e) {
            this.pendingSuggestions = null;
            return;
        }

        if (suggestions.isEmpty()) return;

        List<Suggestion> filteredSuggestions = sortSuggestions(suggestions);

        if (!filteredSuggestions.isEmpty()) {
            int maxWidth = filteredSuggestions.stream()
                    .mapToInt(suggestion -> this.ui.getStringWidth(suggestion.getText()))
                    .max()
                    .orElse(0);

            int maxX = Math.max(0, this.ui.getScreenWidth() - maxWidth - 2);
            int x = clamp(
                    this.ui.screenX(suggestions.getRange().getStart()),
                    0, maxX
            );

            int y = this.config.anchorToBottom ? this.ui.getScreenHeight() - 12 : 72;
            this.suggestions = new SuggestionsList(x, y, maxWidth, filteredSuggestions);
        }
    }

    private List<Suggestion> sortSuggestions(Suggestions suggestions) {
        String inputText = this.ui.getText().substring(0, this.ui.getCursorPosition());
        int lastWordIndex = findLastWordIndex(inputText);
        String currentWord = inputText.substring(lastWordIndex).toLowerCase(Locale.ROOT);

        List<Suggestion> prioritySuggestions = new ArrayList<>();
        List<Suggestion> otherSuggestions = new ArrayList<>();

        for (Suggestion suggestion : suggestions.getList()) {
            String text = suggestion.getText();
            String lower = text.toLowerCase(Locale.ROOT);
            if (lower.equals(currentWord)) continue;

            int colon = lower.indexOf(':');
            boolean matchesPath = colon >= 0 && lower.substring(colon + 1).startsWith(currentWord);
            if (lower.startsWith(currentWord) || lower.startsWith("minecraft:" + currentWord) || matchesPath) {
                prioritySuggestions.add(suggestion);
            } else {
                otherSuggestions.add(suggestion);
            }
        }

        prioritySuggestions.addAll(otherSuggestions);
        return prioritySuggestions;
    }

    public void updateCommandInfo() {
        String text = this.ui.getText();

        if (this.currentParse != null && !this.currentParse.getReader().getString().equals(text)) {
            this.currentParse = null;
            this.pendingSuggestions = null;
        }

        if (!this.keepSuggestions) {
            this.ui.setGhostSuggestion(null);
            this.suggestions = null;
        }

        this.commandUsage.clear();
        StringReader reader = new StringReader(text);
        boolean hasCommandPrefix = reader.canRead() && reader.peek() == '/';

        if (hasCommandPrefix) {
            reader.skip();
        }

        boolean isCommand = this.config.commandsOnly || hasCommandPrefix;
        int cursorPos = this.ui.getCursorPosition();

        if (isCommand) {
            this.processCommandSuggestions(reader, cursorPos);
        } else {
            this.processPlayerNameSuggestions(text, cursorPos);
        }
    }

    private void processCommandSuggestions(StringReader reader, int cursorPos) {
        BrigoRuntime.refreshExternalCommands();
        CommandDispatcher<ISuggestionProvider> dispatcher = BrigoRuntime.dispatcher();
        ISuggestionProvider provider = BrigoRuntime.suggestions();
        if (dispatcher == null || provider == null) return;

        if (this.lastDispatcher != dispatcher) {
            this.lastDispatcher = dispatcher;
            this.currentParse = null;
            this.pendingSuggestions = null;
        }

        if (this.currentParse == null) {
            this.currentParse = dispatcher.parse(reader, provider);
        }

        int minCursor = this.config.onlyShowIfCursorPastError ? reader.getCursor() : 1;

        if (cursorPos >= minCursor && (this.suggestions == null || !this.keepSuggestions)) {
            final CompletableFuture<Suggestions> pending =
                    dispatcher.getCompletionSuggestions(this.currentParse, cursorPos);
            this.pendingSuggestions = pending;
            pending.whenComplete((suggestions, throwable) -> {
                if (this.pendingSuggestions != pending) return;
                if (throwable != null) {
                    this.pendingSuggestions = null;
                    return;
                }
                this.updateUsageInfo();
            });
        }
    }

    private void processPlayerNameSuggestions(String text, int cursorPos) {
        ISuggestionProvider provider = BrigoRuntime.suggestions();
        if (provider == null) return;

        String textToCursor = text.substring(0, cursorPos);
        int lastWordIndex = findLastWordIndex(textToCursor);
        Collection<String> playerNames = provider.getPlayerNames();

        this.pendingSuggestions = ISuggestionProvider.suggest(
                playerNames, new SuggestionsBuilder(textToCursor, lastWordIndex)
        );
    }

    private static int findLastWordIndex(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        int lastIndex = 0;
        Matcher matcher = WHITESPACE_PATTERN.matcher(text);
        while (matcher.find()) {
            lastIndex = matcher.end();
        }
        return lastIndex;
    }

    private void updateUsageInfo() {
        if (this.currentParse == null || this.pendingSuggestions == null || !this.pendingSuggestions.isDone()) {
            return;
        }

        if (this.ui.getCursorPosition() == this.ui.getText().length()) {
            this.processParsingErrors();
        }

        this.commandUsagePosition = 0;
        this.commandUsageWidth = this.ui.getScreenWidth();

        if (this.commandUsage.isEmpty()) {
            this.fillNodeUsage(GRAY);
        }

        this.suggestions = null;

        if (this.allowSuggestions && (BrigoRuntime.config().isAutoOpen() || this.forceShowSuggestions)) {
            this.showSuggestions();
            this.forceShowSuggestions = false;
        }
    }

    private void processParsingErrors() {
        if (this.currentParse == null || this.pendingSuggestions == null) return;

        Suggestions pending;
        try {
            pending = this.pendingSuggestions.join();
        } catch (Exception e) {
            return;
        }

        if (pending.isEmpty() && !this.currentParse.getExceptions().isEmpty()) {
            int literalErrors = 0;

            for (Map.Entry<CommandNode<ISuggestionProvider>, CommandSyntaxException> entry :
                    this.currentParse.getExceptions().entrySet()) {
                CommandSyntaxException exception = entry.getValue();

                if (exception.getType() == CommandSyntaxException.BUILT_IN_EXCEPTIONS.literalIncorrect()) {
                    literalErrors++;
                } else {
                    this.commandUsage.add(formatException(exception));
                }
            }

            if (literalErrors > 0) {
                this.commandUsage.add(formatException(
                        CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create()
                ));
            }
        } else if (this.currentParse.getReader().canRead()) {
            CommandSyntaxException parseException = getParseException(this.currentParse);
            if (parseException != null) {
                this.commandUsage.add(formatException(parseException));
            }
        }
    }

    public static <S> CommandSyntaxException getParseException(ParseResults<S> result) {
        if (!result.getReader().canRead() || result.getReader().getRemaining().trim().isEmpty()) {
            // Trailing whitespace must not turn into a spurious parse error.
            return null;
        } else if (result.getExceptions().size() == 1) {
            return result.getExceptions().values().iterator().next();
        } else if (result.getContext().getRange().isEmpty()) {
            return CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().createWithContext(result.getReader());
        } else {
            return CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(result.getReader());
        }
    }

    private void fillNodeUsage(String color) {
        ParseResults<ISuggestionProvider> parse = this.currentParse;
        CommandDispatcher<ISuggestionProvider> dispatcher = BrigoRuntime.dispatcher();
        ISuggestionProvider provider = BrigoRuntime.suggestions();
        if (parse == null || dispatcher == null || provider == null) {
            return;
        }

        CommandContextBuilder<ISuggestionProvider> context = parse.getContext();
        SuggestionContext<ISuggestionProvider> suggestionContext =
                context.findSuggestionContext(this.ui.getCursorPosition());

        Map<CommandNode<ISuggestionProvider>, String> usageMap =
                dispatcher.getSmartUsage(suggestionContext.parent, provider);

        List<String> usageList = new ArrayList<>();
        int maxWidth = 0;

        for (Map.Entry<CommandNode<ISuggestionProvider>, String> entry : usageMap.entrySet()) {
            if (!(entry.getKey() instanceof LiteralCommandNode)) {
                String usage = color + entry.getValue();
                usageList.add(usage);
                maxWidth = Math.max(maxWidth, this.ui.getStringWidth(entry.getValue()));
            }
        }

        if (!usageList.isEmpty()) {
            this.commandUsage.addAll(usageList);
            this.commandUsagePosition = clamp(
                    this.ui.screenX(suggestionContext.startPos),
                    0, Math.max(0, this.ui.getScreenWidth() - maxWidth)
            );
            this.commandUsageWidth = maxWidth;
        }
    }

    private String formatCommandText(String text, int offset) {
        return this.currentParse != null ? formatParsedCommand(this.currentParse, text, offset) : text;
    }

    static String calculateSuggestionSuffix(String inputText, String suggestionText) {
        return suggestionText.startsWith(inputText) ?
                suggestionText.substring(inputText.length()) : null;
    }

    private static String formatException(CommandSyntaxException exception) {
        String message = exception.getRawMessage() == null ? "" : exception.getRawMessage().getString();
        String context = exception.getContext();

        if (context == null) {
            return message;
        }

        return String.format("%s at position %s: %s", message, exception.getCursor(), context);
    }

    private static String formatParsedCommand(ParseResults<ISuggestionProvider> parseResults,
                                              String command, int offset) {
        String grayCode = GRAY;
        StringBuilder result = new StringBuilder(grayCode);
        int currentPos = 0;
        int colorIndex = -1;

        CommandContextBuilder<ISuggestionProvider> context = parseResults.getContext().getLastChild();
        List<ParsedArgument<ISuggestionProvider, ?>> arguments =
                new ArrayList<>(context.getArguments().values());
        arguments.sort((a, b) -> Integer.compare(a.getRange().getStart(), b.getRange().getStart()));

        for (ParsedArgument<ISuggestionProvider, ?> argument : arguments) {
            colorIndex = (colorIndex + 1) % ARGUMENT_COLORS.length;

            int start = Math.max(argument.getRange().getStart() - offset, 0);
            if (start >= command.length()) break;

            int end = Math.min(argument.getRange().getEnd() - offset, command.length());
            if (end <= 0) continue;

            if (start < currentPos) start = currentPos;
            if (end < start) end = start;

            if (start > currentPos) {
                result.append(command, currentPos, start);
            }

            if (end > start) {
                result.append(ARGUMENT_COLORS[colorIndex]);
                result.append(command, start, end);
                result.append(grayCode);
            }

            currentPos = Math.max(currentPos, end);
        }

        // Handle parsing errors (red text)
        if (parseResults.getReader().canRead()) {
            int errorStart = Math.max(parseResults.getReader().getCursor() - offset, 0);
            if (errorStart < command.length()) {
                int errorEnd = Math.min(errorStart + parseResults.getReader().getRemainingLength(), command.length());
                if (errorStart < currentPos) errorStart = currentPos;
                if (errorStart > currentPos) {
                    result.append(command, currentPos, errorStart);
                }
                if (errorEnd > errorStart) {
                    result.append(RED);
                    result.append(command, errorStart, errorEnd);
                }
                currentPos = Math.max(currentPos, errorEnd);
            }
        }

        if (currentPos < command.length()) {
            result.append(command, currentPos, command.length());
        }
        return result.toString();
    }

    public void render(int mouseX, int mouseY) {
        if (this.suggestions != null) {
            this.suggestions.render(mouseX, mouseY);
        } else if (BrigoRuntime.config().isShowUsage()) {
            this.renderUsageInfo();
        }
    }

    private void renderUsageInfo() {
        for (int i = 0; i < this.commandUsage.size(); i++) {
            String usage = this.commandUsage.get(i);
            int y = this.config.anchorToBottom ?
                    this.ui.getScreenHeight() - 14 - 13 - 12 * i :
                    72 + 12 * i;

            this.ui.drawRect(
                    this.commandUsagePosition - 1,
                    y,
                    this.commandUsagePosition + this.commandUsageWidth + 1,
                    y + 12,
                    this.config.fillColor
            );

            this.ui.drawString(
                    usage,
                    this.commandUsagePosition,
                    y + 2,
                    -1
            );
        }
    }

    public class SuggestionsList {
        private final int boundsX;
        private final int boundsY;
        private final int boundsWidth;
        private final int boundsHeight;
        private final String originalText;
        private final List<Suggestion> entries;
        private int scrollOffset;
        private int selectedIndex;
        private double lastMouseX;
        private double lastMouseY;
        private boolean tabCycles;

        SuggestionsList(int x, int y, int width, List<Suggestion> suggestions) {
            int visibleRows = Math.min(suggestions.size(), config.suggestionLineLimit);
            int actualY = config.anchorToBottom ?
                    y - 3 - visibleRows * 12 : y;

            this.boundsX = x - 1;
            this.boundsY = actualY;
            this.boundsWidth = width + 1;
            this.boundsHeight = visibleRows * 12;
            this.originalText = ui.getText();
            this.entries = suggestions;
            this.select(0);
        }

        private int boundsRight() {
            return this.boundsX + this.boundsWidth;
        }

        private int boundsBottom() {
            return this.boundsY + this.boundsHeight;
        }

        private boolean contains(int pointX, int pointY) {
            return pointX >= this.boundsX && pointX <= this.boundsRight()
                    && pointY >= this.boundsY && pointY <= this.boundsBottom();
        }

        public void render(int mouseX, int mouseY) {
            int visibleCount = Math.min(this.entries.size(), config.suggestionLineLimit);
            boolean hasScrollUp = this.scrollOffset > 0;
            boolean hasScrollDown = this.entries.size() > this.scrollOffset + visibleCount;
            boolean hasMouseMoved = this.lastMouseX != mouseX || this.lastMouseY != mouseY;

            if (hasMouseMoved) {
                this.lastMouseX = mouseX;
                this.lastMouseY = mouseY;
            }

            this.renderScrollIndicators(hasScrollUp, hasScrollDown);
            this.renderSuggestions(mouseX, mouseY, visibleCount, hasMouseMoved);
        }

        private void renderScrollIndicators(boolean hasScrollUp, boolean hasScrollDown) {
            if (hasScrollUp || hasScrollDown) {
                // Top border
                ui.drawRect(boundsX, boundsY - 1, boundsRight(), boundsY, config.fillColor);
                // Bottom border
                ui.drawRect(boundsX, boundsBottom(), boundsRight(), boundsBottom() + 1, config.fillColor);

                if (hasScrollUp) {
                    for (int i = 0; i < boundsWidth; i += 2) {
                        ui.drawRect(boundsX + i, boundsY - 1, boundsX + i + 1, boundsY, -1);
                    }
                }

                if (hasScrollDown) {
                    for (int i = 0; i < boundsWidth; i += 2) {
                        ui.drawRect(boundsX + i, boundsBottom(), boundsX + i + 1, boundsBottom() + 1, -1);
                    }
                }
            }
        }

        private void renderSuggestions(int mouseX, int mouseY, int visibleCount, boolean hasMouseMoved) {
            boolean showTooltip = false;

            for (int i = 0; i < visibleCount; i++) {
                Suggestion suggestion = this.entries.get(i + this.scrollOffset);
                int itemY = boundsY + 12 * i;

                ui.drawRect(boundsX, itemY, boundsRight(), itemY + 12, config.fillColor);

                boolean isHovered = mouseX > boundsX && mouseX < boundsRight()
                        && mouseY > itemY && mouseY < itemY + 12;

                if (isHovered) {
                    if (hasMouseMoved) {
                        this.select(i + this.scrollOffset);
                    }
                    showTooltip = true;
                }

                int textColor = (i + this.scrollOffset == this.selectedIndex) ? -256 : -5592406;
                ui.drawString(suggestion.getText(), boundsX + 1, itemY + 2, textColor);
            }

            if (showTooltip) {
                Message tooltip = this.entries.get(this.selectedIndex).getTooltip();
                if (tooltip != null) {
                    ui.drawHoveringText(tooltip.getString(), mouseX, mouseY);
                }
            }
        }

        public boolean handleMouseClick(int mouseX, int mouseY, int button) {
            if (!this.contains(mouseX, mouseY)) {
                return false;
            }

            if (button == 0) {
                int clickedIndex = (mouseY - boundsY) / 12 + this.scrollOffset;
                if (clickedIndex >= 0 && clickedIndex < this.entries.size()) {
                    this.select(clickedIndex);
                    this.applySuggestion();
                }
            }
            return true;
        }

        public boolean handleMouseScroll(double delta) {
            int maxScroll = Math.max(this.entries.size() - config.suggestionLineLimit, 0);
            if (maxScroll == 0) {
                return false;
            }

            // Scroll the suggestion list regardless of where the cursor is.
            this.scrollOffset = clamp(
                    (int) (this.scrollOffset - delta),
                    0,
                    maxScroll
            );

            int visibleEnd = this.scrollOffset + config.suggestionLineLimit - 1;
            if (this.selectedIndex < this.scrollOffset || this.selectedIndex > visibleEnd) {
                this.select(this.scrollOffset);
            }
            return true;
        }

        public boolean handleKeyPress(int keyCode) {
            switch (keyCode) {
                case KEY_UP:
                    this.cycle(-1);
                    this.tabCycles = false;
                    return true;
                case KEY_DOWN:
                    this.cycle(1);
                    this.tabCycles = false;
                    return true;
                case KEY_TAB:
                    if (this.tabCycles) {
                        this.cycle(ui.isShiftDown() ? -1 : 1);
                    }

                    this.applySuggestion();
                    return true;
                case KEY_ESCAPE:
                    this.hide();
                    return true;
                default:
                    return false;
            }
        }

        public void cycle(int direction) {
            this.select(this.selectedIndex + direction);
            this.updateScrollOffset();
        }

        private void updateScrollOffset() {
            int visibleStart = this.scrollOffset;
            int visibleEnd = this.scrollOffset + config.suggestionLineLimit - 1;

            if (this.selectedIndex < visibleStart) {
                this.scrollOffset = clamp(
                        this.selectedIndex,
                        0,
                        Math.max(this.entries.size() - config.suggestionLineLimit, 0)
                );
            } else if (this.selectedIndex > visibleEnd) {
                this.scrollOffset = clamp(
                        this.selectedIndex + config.lineStartOffset - config.suggestionLineLimit,
                        0,
                        Math.max(this.entries.size() - config.suggestionLineLimit, 0)
                );
            }
        }

        public void select(int index) {
            if (this.entries.isEmpty()) {
                ui.setGhostSuggestion(null);
                return;
            }

            this.selectedIndex = ((index % this.entries.size()) + this.entries.size()) % this.entries.size();

            Suggestion suggestion = this.entries.get(this.selectedIndex);
            String suffix = calculateSuggestionSuffix(ui.getText(), suggestion.apply(this.originalText));
            ui.setGhostSuggestion(BrigoRuntime.config().isGhostPreview() ? suffix : null);
        }

        public void applySuggestion() {
            if (this.entries.isEmpty()) return;

            Suggestion suggestion = this.entries.get(this.selectedIndex);
            keepSuggestions = true;

            String newText = suggestion.apply(this.originalText);
            ui.setText(newText);

            int cursorPos = suggestion.getRange().getStart() + suggestion.getText().length();
            ui.setCursorPosition(cursorPos);
            ui.setSelectionPos(cursorPos);

            this.select(this.selectedIndex);
            keepSuggestions = false;
            this.tabCycles = true;
        }

        public void hide() {
            this.entries.clear();
            SuggestionSession.this.suggestions = null;
            ui.setGhostSuggestion(null);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
