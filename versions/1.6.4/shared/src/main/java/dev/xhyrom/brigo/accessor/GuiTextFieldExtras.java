package dev.xhyrom.brigo.accessor;

import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

public interface GuiTextFieldExtras {
    void brigo$suggestion(@Nullable String suggestion);

    void brigo$textFormatter(BiFunction<String, Integer, String> formatter);

    int brigo$screenX(int position);

    /**
     * Registers a text-change listener. 1.7.10 {@code GuiTextField} has no
     * responder callback, so the chat screen installs its own hook here.
     */
    void brigo$onTextChanged(@Nullable Runnable listener);
}
