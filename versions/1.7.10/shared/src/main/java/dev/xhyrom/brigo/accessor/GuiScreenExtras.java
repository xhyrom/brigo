package dev.xhyrom.brigo.accessor;

/**
 * Exposes a single-line hovering-text draw for the 1.7.10 UI adapter. In
 * 1.7.10 {@code GuiScreen#drawHoveringText(List, int, int)} is protected and
 * the {@code drawHoveringText(String, int, int)} overload does not exist yet
 * (it arrived in 1.11); the mixin invokes the list overload from within a
 * GuiScreen subclass.
 */
public interface GuiScreenExtras {
    void brigo$drawHoveringText(String text, int x, int y);
}
