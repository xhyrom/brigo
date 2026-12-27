package dev.xhyrom.brigo.accessor;

/**
 * Exposes {@code GuiScreen#drawHoveringText(String, int, int)} for the 1.11.2
 * UI adapter. In 1.11.2 this method is protected, whereas it became public in
 * 1.12.2; the mixin invokes it from within a GuiScreen subclass.
 */
public interface GuiScreenExtras {
    void brigo$drawHoveringText(String text, int x, int y);
}
