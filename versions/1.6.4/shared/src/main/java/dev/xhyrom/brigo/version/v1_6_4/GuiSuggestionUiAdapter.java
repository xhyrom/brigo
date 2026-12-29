package dev.xhyrom.brigo.version.v1_6_4;

import dev.xhyrom.brigo.accessor.GuiTextFieldExtras;
import dev.xhyrom.brigo.lattice.ui.SuggestionUiAdapter;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import java.util.function.BiFunction;

/**
 * Minecraft 1.6.4 {@link SuggestionUiAdapter}: wraps the chat screen and its
 * {@link GuiTextField} so {@code SuggestionSession} can drive text, ghost
 * preview, formatting and suggestion list rendering.
 */
public final class GuiSuggestionUiAdapter implements SuggestionUiAdapter {
    private final GuiScreen screen;
    private final GuiTextField input;
    private final FontRenderer fontRenderer;

    public GuiSuggestionUiAdapter(GuiScreen screen, GuiTextField input, FontRenderer fontRenderer) {
        this.screen = screen;
        this.input = input;
        this.fontRenderer = fontRenderer;
    }

    @Override
    public String getText() {
        return this.input.getText();
    }

    @Override
    public int getCursorPosition() {
        return this.input.getCursorPosition();
    }

    @Override
    public void setText(String text) {
        this.input.setText(text);
    }

    @Override
    public void setCursorPosition(int position) {
        this.input.setCursorPosition(position);
    }

    @Override
    public void setSelectionPos(int position) {
        this.input.setSelectionPos(position);
    }

    @Override
    public int screenX(int position) {
        return ((GuiTextFieldExtras) this.input).brigo$screenX(position);
    }

    @Override
    public void setGhostSuggestion(String suggestion) {
        ((GuiTextFieldExtras) this.input).brigo$suggestion(suggestion);
    }

    @Override
    public void setTextFormatter(BiFunction<String, Integer, String> formatter) {
        ((GuiTextFieldExtras) this.input).brigo$textFormatter(formatter);
    }

    @Override
    public int getScreenWidth() {
        return this.screen.width;
    }

    @Override
    public int getScreenHeight() {
        return this.screen.height;
    }

    @Override
    public int getStringWidth(String text) {
        return this.fontRenderer.getStringWidth(text);
    }

    @Override
    public void drawRect(int x1, int y1, int x2, int y2, int color) {
        Gui.drawRect(x1, y1, x2, y2, color);
    }

    @Override
    public void drawString(String text, int x, int y, int color) {
        this.fontRenderer.drawStringWithShadow(text, x, y, color);
    }

    @Override
    public void drawHoveringText(String text, int x, int y) {
        if (text == null) return;

        int width = this.fontRenderer.getStringWidth(text);
        int textX = x + 12;
        int textY = y - 12;
        Gui.drawRect(textX - 3, textY - 3, textX + width + 3, textY + 11, 0xF0100010);
        Gui.drawRect(textX - 2, textY - 2, textX + width + 2, textY + 10, 0xF0100010);
        Gui.drawRect(textX - 2, textY - 2, textX + width + 2, textY + 9, 0xFF000000);
        this.fontRenderer.drawStringWithShadow(text, textX, textY, -1);
    }

    @Override
    public boolean isShiftDown() {
        return GuiScreen.isShiftKeyDown();
    }
}
