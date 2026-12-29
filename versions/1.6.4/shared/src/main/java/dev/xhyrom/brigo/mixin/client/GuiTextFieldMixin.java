package dev.xhyrom.brigo.mixin.client;

import dev.xhyrom.brigo.accessor.GuiTextFieldExtras;
import dev.xhyrom.brigo.config.BrigoConfig;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.Tessellator;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiFunction;

@Mixin(GuiTextField.class)
public abstract class GuiTextFieldMixin implements GuiTextFieldExtras {
    @Shadow private String text;
    @Shadow @Final private FontRenderer fontRenderer;
    @Shadow @Final private int xPos;
    @Shadow @Final private int yPos;
    @Shadow @Final private int width;
    @Shadow @Final private int height;
    @Shadow private int cursorPosition;
    @Shadow private int lineScrollOffset;
    @Shadow private int selectionEnd;
    @Shadow private boolean isFocused;
    @Shadow private int cursorCounter;
    @Shadow private boolean isEnabled;
    @Shadow private int enabledColor;
    @Shadow private int disabledColor;
    @Shadow private boolean enableBackgroundDrawing;

    @Shadow public abstract void setText(String textIn);
    @Shadow public abstract boolean getVisible();
    @Shadow public abstract boolean getEnableBackgroundDrawing();
    @Shadow public abstract int getWidth();
    @Shadow public abstract int getMaxStringLength();

    @Unique private String brigo$currentSuggestion;
    @Unique private BiFunction<String, Integer, String> brigo$textFormatter =
            new BiFunction<String, Integer, String>() {
                @Override
                public String apply(String text, Integer pos) {
                    return text;
                }
            };
    @Unique private Runnable brigo$changeListener;

    @Inject(method = "setText", at = @At("TAIL"))
    private void onTextSet(String text, CallbackInfo ci) {
        this.brigo$notifyTextChanged();
    }

    @Inject(method = "writeText", at = @At("TAIL"))
    private void onWriteText(String text, CallbackInfo ci) {
        this.brigo$notifyTextChanged();
    }

    @Inject(method = "deleteFromCursor", at = @At("TAIL"))
    private void onDeleteFromCursor(int count, CallbackInfo ci) {
        this.brigo$notifyTextChanged();
    }

    @Inject(method = "deleteWords", at = @At("TAIL"))
    private void onDeleteWords(int count, CallbackInfo ci) {
        this.brigo$notifyTextChanged();
    }

    @Unique
    private void brigo$notifyTextChanged() {
        if (!BrigoConfig.isEnabled()) return;

        Runnable listener = this.brigo$changeListener;
        if (listener != null) {
            listener.run();
        }
    }

    @Inject(method = "drawTextBox", at = @At("HEAD"), cancellable = true)
    private void renderCustomTextBox(CallbackInfo ci) {
        if (!BrigoConfig.isEnabled()) {
            return;
        }

        if (!this.getVisible()) {
            ci.cancel();
            return;
        }

        this.brigo$renderBackground();

        int textColor = this.isEnabled ? this.enabledColor : this.disabledColor;
        int cursorPos = this.cursorPosition - this.lineScrollOffset;
        int selectionEnd = this.selectionEnd - this.lineScrollOffset;

        String visibleText = this.fontRenderer.trimStringToWidth(
                this.text.substring(this.lineScrollOffset),
                this.getWidth()
        );
        int visibleLength = visibleText.length();

        boolean shouldShowCursor = cursorPos >= 0 && cursorPos <= visibleLength;
        boolean showBlinkingCursor = this.isFocused && this.cursorCounter / 6 % 2 == 0 && shouldShowCursor;

        int textX = this.enableBackgroundDrawing ? this.xPos + 4 : this.xPos;
        int textY = this.enableBackgroundDrawing ? this.yPos + (this.height - 8) / 2 : this.yPos;
        int renderX = textX;

        selectionEnd = brigo$clamp(selectionEnd, 0, visibleLength);

        if (!visibleText.isEmpty()) {
            String textBeforeCursor = shouldShowCursor ? visibleText.substring(0, cursorPos) : visibleText;
            renderX = this.fontRenderer.drawStringWithShadow(
                    this.brigo$textFormatter.apply(textBeforeCursor, this.lineScrollOffset),
                    textX,
                    textY,
                    textColor
            );
        }

        boolean moreTextAfterCursor = this.cursorPosition < this.text.length() || this.text.length() >= this.getMaxStringLength();
        int cursorX = renderX;

        if (!shouldShowCursor) {
            cursorX = cursorPos > 0 ? textX + this.getWidth() : textX;
        } else if (moreTextAfterCursor) {
            cursorX = renderX - 1;
            renderX--;
        }

        if (!visibleText.isEmpty() && shouldShowCursor && cursorPos < visibleLength) {
            renderX = this.fontRenderer.drawStringWithShadow(
                    this.brigo$textFormatter.apply(
                            visibleText.substring(cursorPos),
                            this.lineScrollOffset + cursorPos
                    ),
                    renderX,
                    textY,
                    textColor
            );
        }

        if (!moreTextAfterCursor && this.brigo$currentSuggestion != null) {
            this.fontRenderer.drawStringWithShadow(
                    this.brigo$currentSuggestion,
                    renderX,
                    textY,
                    -8355712
            );
        }

        if (showBlinkingCursor) {
            if (moreTextAfterCursor) {
                Gui.drawRect(cursorX, textY - 1, cursorX + 1, textY + 1 + this.fontRenderer.FONT_HEIGHT, -3092272);
            } else {
                this.fontRenderer.drawStringWithShadow("_", cursorX, textY, textColor);
            }
        }

        if (selectionEnd != cursorPos) {
            int selectionX = textX + this.fontRenderer.getStringWidth(visibleText.substring(0, selectionEnd));
            this.brigo$drawCursorVertical(cursorX, textY - 1, selectionX - 1, textY + 1 + this.fontRenderer.FONT_HEIGHT);
        }

        ci.cancel();
    }

    @Unique
    private void brigo$renderBackground() {
        if (this.getEnableBackgroundDrawing()) {
            Gui.drawRect(this.xPos - 1, this.yPos - 1, this.xPos + this.width + 1, this.yPos + this.height + 1, -6250336);
            Gui.drawRect(this.xPos, this.yPos, this.xPos + this.width, this.yPos + this.height, -16777216);
        }
    }

    @Unique
    private void brigo$drawCursorVertical(int startX, int startY, int endX, int endY) {
        if (startX < endX) {
            int swap = startX;
            startX = endX;
            endX = swap;
        }

        if (startY < endY) {
            int swap = startY;
            startY = endY;
            endY = swap;
        }

        Tessellator tessellator = Tessellator.instance;
        GL11.glColor4f(0.0F, 0.0F, 255.0F, 255.0F);
        GL11.glDisable(3553);
        GL11.glEnable(3058);
        GL11.glLogicOp(5387);
        tessellator.startDrawingQuads();
        tessellator.addVertex(startX, endY, 0.0);
        tessellator.addVertex(endX, endY, 0.0);
        tessellator.addVertex(endX, startY, 0.0);
        tessellator.addVertex(startX, startY, 0.0);
        tessellator.draw();
        GL11.glDisable(3058);
        GL11.glEnable(3553);
    }

    @Unique
    @Override
    public void brigo$onTextChanged(@Nullable Runnable listener) {
        this.brigo$changeListener = listener;
    }

    @Unique
    @Override
    public void brigo$suggestion(@Nullable String suggestion) {
        this.brigo$currentSuggestion = suggestion;
    }

    @Unique
    @Override
    public void brigo$textFormatter(BiFunction<String, Integer, String> formatter) {
        this.brigo$textFormatter = formatter;
    }

    @Unique
    @Override
    public int brigo$screenX(int position) {
        int baseX = this.xPos + (this.enableBackgroundDrawing ? 4 : 0);
        int pos = brigo$clamp(position, 0, this.text.length());

        if (pos <= this.lineScrollOffset) {
            return baseX;
        }

        return baseX + this.fontRenderer.getStringWidth(this.text.substring(this.lineScrollOffset, pos));
    }

    // Keep the mixin independent of mapping-specific helper names.
    @Unique
    private static int brigo$clamp(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }
}
