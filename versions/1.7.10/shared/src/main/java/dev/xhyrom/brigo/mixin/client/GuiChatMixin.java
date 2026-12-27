package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.GuiScreenExtras;
import dev.xhyrom.brigo.accessor.GuiTextFieldExtras;
import dev.xhyrom.brigo.config.BrigoConfig;
import dev.xhyrom.brigo.lattice.BrigoRuntime;
import dev.xhyrom.brigo.lattice.ui.SuggestionSession;
import dev.xhyrom.brigo.version.v1_7_10.GuiSuggestionUiAdapter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;

@Mixin(GuiChat.class)
public class GuiChatMixin extends GuiScreen implements GuiScreenExtras {
    @Shadow protected GuiTextField inputField;
    @Shadow private String defaultInputFieldText;

    @Unique private SuggestionSession brigo$suggestionSession;

    @Unique
    @Override
    public void brigo$drawHoveringText(String text, int x, int y) {
        // 1.7.10 only exposes the List overload.
        this.drawHoveringText(Collections.singletonList(text), x, y);
    }

    @Inject(method = "initGui", at = @At("TAIL"))
    private void onInitGui(CallbackInfo ci) {
        if (!BrigoConfig.isEnabled()) return;

        BrigoRuntime.ensureFallbackCommands();
        this.brigo$initializeSuggestionSession();
    }

    @Unique
    private void brigo$initializeSuggestionSession() {
        SuggestionSession.CommandSuggestionsConfig config =
                new SuggestionSession.CommandSuggestionsConfig(
                        false,
                        false,
                        1,
                        BrigoConfig.getLineLimit(),
                        BrigoConfig.isAnchorToBottom(),
                        BrigoConfig.getFillColor()
                );

        GuiSuggestionUiAdapter ui = new GuiSuggestionUiAdapter(
                this, this.inputField, this.fontRendererObj
        );
        this.brigo$suggestionSession = new SuggestionSession(ui, config);
        this.brigo$suggestionSession.allowSuggestions(!this.inputField.getText().isEmpty());
        this.brigo$suggestionSession.updateCommandInfo();

        // 1.7.10 GuiTextField has no GuiResponder callback; hook its text
        // mutations directly so typing, history and click-insert behave like
        // the newer responder-driven adapters.
        ((GuiTextFieldExtras) this.inputField).brigo$onTextChanged(() -> this.brigo$onInputTextChanged());
    }

    @Unique
    private void brigo$onInputTextChanged() {
        if (this.brigo$suggestionSession == null || this.inputField == null) return;
        if (!BrigoConfig.isEnabled()) return;

        String currentText = this.inputField.getText();
        this.brigo$suggestionSession.allowSuggestions(!currentText.equals(this.defaultInputFieldText));
        this.brigo$suggestionSession.updateCommandInfo();
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true)
    private void onHandleMouseInput(CallbackInfo ci) {
        if (this.brigo$suggestionSession != null &&
                this.brigo$suggestionSession.handleMouseScroll(Mouse.getEventDWheel())) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (this.brigo$suggestionSession != null &&
                this.brigo$suggestionSession.handleMouseClick(mouseX, mouseY, mouseButton)) {
            ci.cancel();
        }
    }

    @Inject(method = "getSentHistory", at = @At("RETURN"))
    private void onHistoryNavigation(int msgPos, CallbackInfo ci) {
        if (this.brigo$suggestionSession != null) {
            this.brigo$suggestionSession.allowSuggestions(false);
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (this.brigo$suggestionSession != null) {
            this.brigo$suggestionSession.render(mouseX, mouseY);
        }
    }

    // 1.7.10 performs vanilla player-name/server tab completion directly in
    // GuiChat (there is no ChatTabCompleter class). Cancel that path while
    // Brigo is enabled; suggestions are computed by the shared session and
    // server responses are routed through the runtime queue.
    @Inject(method = "autocompletePlayerNames", at = @At("HEAD"), cancellable = true)
    private void onAutocompletePlayerNames(CallbackInfo ci) {
        if (BrigoConfig.isEnabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "onAutocompleteResponse", at = @At("HEAD"), cancellable = true)
    private void onAutocompleteResponse(String[] matches, CallbackInfo ci) {
        if (BrigoConfig.isEnabled()) {
            ci.cancel();
        }
    }

    @Override
    public void handleKeyboardInput() {
        if (Keyboard.getEventKeyState() && this.brigo$suggestionSession != null &&
                this.brigo$suggestionSession.handleKeyPress(Keyboard.getEventKey())) {
            this.mc.dispatchKeypresses();
            return;
        }

        super.handleKeyboardInput();
    }
}
