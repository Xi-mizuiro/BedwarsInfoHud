package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;

import java.io.IOException;

/**
 * Editor for the fixed prefix prepended to every public-chat summary message.
 */
public class GuiSendPrefixSettings extends GuiScreen {

    private static final int BTN_BACK = 0;
    private static final int BTN_CLEAR = 1;
    private static final int FIELD_ID = 301;

    private final GuiScreen parent;
    private final HudConfig cfg;

    private GuiTextField prefixField;
    private GuiButton btnClear;
    private GuiButton btnBack;

    private int top;
    private int fieldX;
    private int fieldY;
    private int fieldWidth;
    private int cursorTicks;

    public GuiSendPrefixSettings(GuiScreen parent) {
        this.parent = parent;
        this.cfg = BedwarsInfoHud.config;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        cursorTicks = 0;
        top = Math.max(18, Math.min(50, height / 2 - 90));
        fieldWidth = Math.min(300, Math.max(140, width - 40));
        fieldX = width / 2 - fieldWidth / 2;
        fieldY = top + 54;

        prefixField = new GuiTextField(FIELD_ID, fontRendererObj, fieldX, fieldY, fieldWidth, 20);
        prefixField.setMaxStringLength(HudConfig.MAX_SEND_PREFIX_LENGTH);
        prefixField.setFocused(true);
        prefixField.setText(cfg == null ? "" : HudConfig.normalizeSendPrefix(cfg.publicSendPrefix));

        int gap = 4;
        int half = (fieldWidth - gap) / 2;
        int rightX = fieldX + fieldWidth - half;
        btnClear = new GuiButton(BTN_CLEAR, fieldX, fieldY + 52, half, 20,
                I18n.format("bwinfohud.gui.sendPrefix.clear"));
        btnBack = new GuiButton(BTN_BACK, rightX, fieldY + 52, half, 20,
                I18n.format("bwinfohud.gui.sendPrefix.back"));
        buttonList.add(btnClear);
        buttonList.add(btnBack);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (prefixField != null) {
            prefixField.updateCursorCounter();
        }
        cursorTicks++;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.sendPrefix.title"),
                width / 2, top, 0xFFFFFF);
        String hint1 = fontRendererObj.trimStringToWidth(
                I18n.format("bwinfohud.gui.sendPrefix.hint1"), Math.max(20, width - 16));
        String hint2 = fontRendererObj.trimStringToWidth(
                I18n.format("bwinfohud.gui.sendPrefix.hint2"), Math.max(20, width - 16));
        drawCenteredString(fontRendererObj, hint1, width / 2, top + 18, 0xA0A0A0);
        drawCenteredString(fontRendererObj, hint2, width / 2, top + 30, 0xA0A0A0);
        super.drawScreen(mouseX, mouseY, partialTicks);

        prefixField.drawTextBox();
        if (prefixField.getText().isEmpty()) {
            String placeholder = I18n.format("bwinfohud.gui.sendPrefix.placeholder");
            String clipped = fontRendererObj.trimStringToWidth(placeholder, Math.max(10, fieldWidth - 10));
            fontRendererObj.drawString(clipped, fieldX + 5, fieldY + 6, 0x808080);
            if (prefixField.isFocused() && cursorTicks / 6 % 2 == 0) {
                fontRendererObj.drawStringWithShadow("_", fieldX + 4, fieldY + 6, 0xE0E0E0);
            }
        }
        String previewPrefix = HudConfig.normalizeSendPrefix(prefixField.getText());
        String preview = fontRendererObj.trimStringToWidth(
                I18n.format("bwinfohud.gui.sendPrefix.preview", previewPrefix),
                Math.max(20, width - 16));
        int previewX = Math.max(4, width / 2 - fontRendererObj.getStringWidth(preview) / 2);
        fontRendererObj.drawString(preview, previewX, fieldY + 30, 0xCCCCCC);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        boolean overField = mouseX >= fieldX && mouseX < fieldX + fieldWidth
                && mouseY >= fieldY && mouseY < fieldY + 20;
        if (overField && prefixField != null) {
            prefixField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == BTN_CLEAR) {
            prefixField.setText("");
            applyPrefix();
            prefixField.setFocused(true);
            return;
        }
        if (button.id == BTN_BACK) {
            applyPrefix();
            mc.displayGuiScreen(parent);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1 || keyCode == 28) {
            applyPrefix();
            mc.displayGuiScreen(parent);
            return;
        }
        if (prefixField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        applyPrefix();
        super.onGuiClosed();
    }

    private void applyPrefix() {
        if (cfg == null || prefixField == null) {
            return;
        }
        String normalized = HudConfig.normalizeSendPrefix(prefixField.getText());
        if (!normalized.equals(cfg.publicSendPrefix)) {
            cfg.publicSendPrefix = normalized;
            cfg.save();
        }
    }
}