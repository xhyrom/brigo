package dev.xhyrom.brigo.accessor;

/**
 * Exposes hovering-text drawing for the 1.4.7 UI adapter. In 1.4.7
 * {@code GuiScreen} has no {@code drawHoveringText} helper yet, so the chat
 * mixin draws a small tooltip box itself.
 */
public interface GuiScreenExtras {
    void brigo$drawHoveringText(String text, int x, int y);
}
