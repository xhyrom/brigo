package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.client.gui.CommandSuggestions;
import dev.xhyrom.brigo.config.BrigoConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiChat.class)
public class GuiChatMixin extends GuiScreen {
    @Shadow protected GuiTextField inputField;
    @Shadow private String defaultInputFieldText;

    @Unique private CommandSuggestions brigo$commandSuggestions;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void onInitGui(CallbackInfo ci) {
        if (!BrigoConfig.isEnabled()) return;

        this.brigo$setupInputResponder();
        this.brigo$initializeCommandSuggestions();
    }

    @Unique
    private void brigo$setupInputResponder() {
        this.inputField.setGuiResponder(new GuiPageButtonList.GuiResponder() {
            @Override
            public void setEntryValue(int id, boolean value) {}

            @Override
            public void setEntryValue(int id, float value) {}

            @Override
            public void setEntryValue(int id, String value) {
                if (brigo$commandSuggestions == null) return;

                String currentText = inputField.getText();

                brigo$commandSuggestions.allowSuggestions(!currentText.equals(defaultInputFieldText));
                brigo$commandSuggestions.updateCommandInfo();
            }
        });
    }

    @Unique
    private void brigo$initializeCommandSuggestions() {
        CommandSuggestions.CommandSuggestionsConfig config =
                new CommandSuggestions.CommandSuggestionsConfig(
                        false,
                        false,
                        1,
                        BrigoConfig.getLineLimit(),
                        BrigoConfig.isAnchorToBottom(),
                        BrigoConfig.getFillColor()
                );

        this.brigo$commandSuggestions = new CommandSuggestions(
                this.mc, this, this.inputField, this.fontRenderer, config
        );
        this.brigo$commandSuggestions.allowSuggestions(!this.inputField.getText().isEmpty());
        this.brigo$commandSuggestions.updateCommandInfo();
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true)
    private void onHandleMouseInput(CallbackInfo ci) {
        if (this.brigo$commandSuggestions != null &&
                this.brigo$commandSuggestions.handleMouseScroll(Mouse.getEventDWheel())) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void onMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (this.brigo$commandSuggestions != null &&
                this.brigo$commandSuggestions.handleMouseClick(mouseX, mouseY, mouseButton)) {
            ci.cancel();
        }
    }

    @Inject(method = "getSentHistory", at = @At("RETURN"))
    private void onHistoryNavigation(int msgPos, CallbackInfo ci) {
        if (this.brigo$commandSuggestions != null) {
            this.brigo$commandSuggestions.allowSuggestions(false);
        }
    }

    @Inject(method = "drawScreen", at = @At("TAIL"))
    private void onDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (this.brigo$commandSuggestions != null) {
            this.brigo$commandSuggestions.render(mouseX, mouseY);
        }
    }

    @Override
    public void handleKeyboardInput() {
        if (Keyboard.getEventKeyState() && this.brigo$commandSuggestions != null &&
                this.brigo$commandSuggestions.handleKeyPress(Keyboard.getEventKey())) {
            this.mc.dispatchKeypresses();
            return;
        }

        super.handleKeyboardInput();
    }

    @Override
    public void onResize(Minecraft mc, int width, int height) {
        if (this.inputField == null) {
            this.setWorldAndResolution(mc, width, height);
            return;
        }

        String currentText = this.inputField.getText();
        int cursorPosition = this.inputField.getCursorPosition();
        int selectionEnd = this.inputField.getSelectionEnd();

        this.setWorldAndResolution(mc, width, height);
        this.inputField.setText(currentText);
        this.inputField.setCursorPosition(Math.min(cursorPosition, currentText.length()));
        this.inputField.setSelectionPos(Math.min(selectionEnd, currentText.length()));

        if (this.brigo$commandSuggestions != null) {
            this.brigo$commandSuggestions.updateCommandInfo();
        }
    }
}
