package dev.xhyrom.brigo.lattice.ui;

import java.util.function.BiFunction;

/**
 * Render/input-neutral view of the chat input field and its screen that the
 * {@link SuggestionSession} drives. Version adapters wrap the real GUI classes
 * with this contract and perform the actual Minecraft drawing.
 */
public interface SuggestionUiAdapter {
    String getText();

    int getCursorPosition();

    void setText(String text);

    void setCursorPosition(int position);

    void setSelectionPos(int position);

    /**
     * Screen X coordinate of the given text position inside the input field.
     */
    int screenX(int position);

    /**
     * Shows the ghost (inline preview) suggestion in the input field; a
     * {@code null} suggestion clears it.
     */
    void setGhostSuggestion(String suggestion);

    /**
     * Installs the syntax formatter, called as {@code (text, lineScrollOffset)}
     * while the input field draws its text.
     */
    void setTextFormatter(BiFunction<String, Integer, String> formatter);

    int getScreenWidth();

    int getScreenHeight();

    /**
     * Pixel width of {@code text}; formatting tokens must not count.
     */
    int getStringWidth(String text);

    void drawRect(int x1, int y1, int x2, int y2, int color);

    /**
     * Draws {@code text} with shadow, like the legacy
     * {@code FontRenderer#drawStringWithShadow}.
     */
    void drawString(String text, int x, int y, int color);

    void drawHoveringText(String text, int x, int y);

    /**
     * Whether shift is currently held (shift-Tab cycles suggestions
     * backwards).
     */
    boolean isShiftDown();
}
