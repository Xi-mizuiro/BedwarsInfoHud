package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;

/**
 * GuiTextField with an optional placeholder. The placeholder is painted after
 * the field, then the blinking caret is repainted on top using the same counter
 * phase as GuiTextField so the hint text can never cover the caret.
 */
class PlaceholderTextField extends GuiTextField {

    private final FontRenderer fontRenderer;
    private final int fieldX;
    private final int fieldY;
    private final int fieldHeight;
    private String placeholder = "";
    private int placeholderWidth = 60;
    private int caretTicks;

    PlaceholderTextField(int id, FontRenderer fontRenderer, int x, int y, int width, int height) {
        super(id, fontRenderer, x, y, width, height);
        this.fontRenderer = fontRenderer;
        this.fieldX = x;
        this.fieldY = y;
        this.fieldHeight = height;
    }

    void setPlaceholder(String placeholder, int maxWidth) {
        this.placeholder = placeholder == null ? "" : placeholder;
        this.placeholderWidth = Math.max(10, maxWidth);
    }

    @Override
    public void updateCursorCounter() {
        super.updateCursorCounter();
        caretTicks++;
    }

    @Override
    public void setFocused(boolean focused) {
        boolean wasFocused = isFocused();
        super.setFocused(focused);
        if (focused && !wasFocused) {
            caretTicks = 0;
        }
    }

    void drawTextBoxWithPlaceholder() {
        super.drawTextBox();
        if (!getText().isEmpty() || placeholder.isEmpty()) {
            return;
        }
        String clipped = fontRenderer.trimStringToWidth(placeholder, placeholderWidth);
        int textX = fieldX + 5;
        int textY = fieldY + (fieldHeight - 8) / 2;
        fontRenderer.drawString(clipped, textX, textY, 0x808080);
        if (isFocused() && caretTicks / 6 % 2 == 0) {
            fontRenderer.drawStringWithShadow("_", fieldX + 4, textY, 0xE0E0E0);
        }
    }
}