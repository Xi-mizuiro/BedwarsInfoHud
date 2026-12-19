package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Groups death-summary appearance settings and public-chat sending settings
 * into one subpage so the main settings panel stays compact.
 */
public class GuiSummarySendSettings extends GuiScreen {

    private static final long TOOLTIP_RESUME_DELAY_MS = 600L;

    private static final int BTN_BACK = 0;
    private static final int BTN_STYLE = 1;
    private static final int BTN_MODULES = 2;
    private static final int BTN_PREFIX = 3;

    private final GuiScreen parent;
    private final HudConfig cfg;

    private GuiButton btnStyle;
    private GuiButton btnModules;
    private GuiButton btnPrefix;
    private GuiButton btnBack;
    private GuiSendIntervalSlider btnInterval;

    private long intervalTooltipHiddenUntil;

    public GuiSummarySendSettings(GuiScreen parent) {
        this.parent = parent;
        this.cfg = BedwarsInfoHud.config;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int widest = 0;
        widest = Math.max(widest, fontRendererObj.getStringWidth(I18n.format(
                "bwinfohud.gui.combat.style", I18n.format("bwinfohud.gui.combat.style.detailed"))));
        widest = Math.max(widest, fontRendererObj.getStringWidth(I18n.format(
                "bwinfohud.gui.combat.style", I18n.format("bwinfohud.gui.combat.style.compact"))));
        widest = Math.max(widest, fontRendererObj.getStringWidth(
                I18n.format("bwinfohud.gui.combat.modules")));
        widest = Math.max(widest, fontRendererObj.getStringWidth(
                I18n.format("bwinfohud.gui.combat.sendPrefix")));
        widest = Math.max(widest, fontRendererObj.getStringWidth(
                I18n.format("bwinfohud.gui.summary.back")));

        int gap = 4;
        int halfAvailable = Math.max(40, (width - gap) / 2 - 12);
        int minWidth = Math.min(98, halfAvailable);
        int buttonWidth = Math.max(minWidth,
                Math.min(halfAvailable, widest + 12));
        int totalWidth = buttonWidth * 2 + gap;
        int left = width / 2 - buttonWidth - gap / 2;
        int right = width / 2 + gap / 2;
        int top = Math.max(52, (height - 68) / 2);
        if (top + 68 > height - 2) {
            top = Math.max(46, height - 70);
        }

        btnStyle = new GuiButton(BTN_STYLE, left, top, buttonWidth, 20, "");
        btnModules = new GuiButton(BTN_MODULES, right, top, buttonWidth, 20, "");
        btnInterval = new GuiSendIntervalSlider(17, left, top + 24, totalWidth, 20, cfg);
        btnPrefix = new GuiButton(BTN_PREFIX, left, top + 48, buttonWidth, 20, "");
        btnBack = new GuiButton(BTN_BACK, right, top + 48, buttonWidth, 20,
                I18n.format("bwinfohud.gui.summary.back"));
        buttonList.add(btnStyle);
        buttonList.add(btnModules);
        buttonList.add(btnInterval);
        buttonList.add(btnPrefix);
        buttonList.add(btnBack);
        updateLabels();
    }

    private void updateLabels() {
        btnStyle.displayString = I18n.format("bwinfohud.gui.combat.style",
                I18n.format(styleKey(cfg.combatSummaryStyle)));
        btnModules.displayString = I18n.format("bwinfohud.gui.combat.modules");
        btnPrefix.displayString = I18n.format("bwinfohud.gui.combat.sendPrefix");
    }

    private static String styleKey(int style) {
        return style == HudConfig.SUMMARY_COMPACT
                ? "bwinfohud.gui.combat.style.compact"
                : "bwinfohud.gui.combat.style.detailed";
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case BTN_BACK:
                mc.displayGuiScreen(parent);
                return;
            case BTN_STYLE:
                cfg.combatSummaryStyle = cfg.combatSummaryStyle == HudConfig.SUMMARY_COMPACT
                        ? HudConfig.SUMMARY_DETAILED : HudConfig.SUMMARY_COMPACT;
                break;
            case BTN_MODULES:
                mc.displayGuiScreen(new GuiSummarySettings(this));
                return;
            case BTN_PREFIX:
                mc.displayGuiScreen(new GuiSendPrefixSettings(this));
                return;
            default:
                return;
        }
        cfg.save();
        updateLabels();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        if (btnInterval != null && btnInterval.isDragging()) {
            if (Mouse.isButtonDown(0)) {
                int scaledX = Mouse.getX() * this.width / this.mc.displayWidth;
                btnInterval.dragTo(scaledX);
            } else {
                btnInterval.stopDragging();
                intervalTooltipHiddenUntil = System.currentTimeMillis() + TOOLTIP_RESUME_DELAY_MS;
            }
        }
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.summarySend.title"),
                width / 2, 12, 0xFFFFFF);
        String hint1 = fontRendererObj.trimStringToWidth(
                I18n.format("bwinfohud.gui.summarySend.hint1"), Math.max(20, width - 16));
        String hint2 = fontRendererObj.trimStringToWidth(
                I18n.format("bwinfohud.gui.summarySend.hint2"), Math.max(20, width - 16));
        drawCenteredString(fontRendererObj, hint1, width / 2, 24, 0xA0A0A0);
        drawCenteredString(fontRendererObj, hint2, width / 2, 36, 0xA0A0A0);
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawButtonTooltips(mouseX, mouseY);
    }

    private void drawButtonTooltips(int mouseX, int mouseY) {
        if (btnInterval != null && btnInterval.isDragging()) {
            return;
        }
        String prefix;
        if (isOverButton(btnStyle, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.style.tooltip";
        } else if (isOverButton(btnModules, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.modules.tooltip";
        } else if (isOverButton(btnInterval, mouseX, mouseY)) {
            if (System.currentTimeMillis() < intervalTooltipHiddenUntil) {
                return;
            }
            prefix = "bwinfohud.gui.combat.sendInterval.tooltip";
        } else if (isOverButton(btnPrefix, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.sendPrefix.tooltip";
        } else {
            return;
        }
        List<String> lines = new ArrayList<String>();
        lines.add(I18n.format(prefix + ".1"));
        lines.add(I18n.format(prefix + ".2"));
        drawHoveringText(lines, mouseX, mouseY);
    }

    private boolean isOverButton(GuiButton button, int mouseX, int mouseY) {
        return button != null
                && mouseX >= button.xPosition && mouseY >= button.yPosition
                && mouseX < button.xPosition + button.width
                && mouseY < button.yPosition + button.height;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (btnInterval != null && btnInterval.isDragging()) {
            btnInterval.dragTo(mouseX);
            return;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (btnInterval != null && btnInterval.isDragging()) {
            btnInterval.stopDragging();
            intervalTooltipHiddenUntil = System.currentTimeMillis() + TOOLTIP_RESUME_DELAY_MS;
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        intervalTooltipHiddenUntil = 0L;
        cfg.save();
        super.onGuiClosed();
    }
}