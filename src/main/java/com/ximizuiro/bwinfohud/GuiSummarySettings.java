package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import java.io.IOException;

/**
 * Toggles the individual sections of the death summary without crowding the
 * main settings grid.
 */
public class GuiSummarySettings extends GuiScreen {

    private static final int BTN_OVERVIEW = 0;
    private static final int BTN_HITS = 1;
    private static final int BTN_TOTALS = 2;
    private static final int BTN_TYPES = 3;
    private static final int BTN_BACK = 4;

    private static final String[] LABEL_KEYS = {
            "bwinfohud.gui.summary.overview",
            "bwinfohud.gui.summary.hits",
            "bwinfohud.gui.summary.totals",
            "bwinfohud.gui.summary.types"
    };

    private final GuiScreen parent;
    private final HudConfig cfg;

    private GuiButton btnOverview;
    private GuiButton btnHits;
    private GuiButton btnTotals;
    private GuiButton btnTypes;

    public GuiSummarySettings(GuiScreen parent) {
        this.parent = parent;
        this.cfg = BedwarsInfoHud.config;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int widest = 0;
        for (int i = 0; i < LABEL_KEYS.length; i++) {
            widest = Math.max(widest, fontRendererObj.getStringWidth(
                    I18n.format(LABEL_KEYS[i], state(true))));
            widest = Math.max(widest, fontRendererObj.getStringWidth(
                    I18n.format(LABEL_KEYS[i], state(false))));
        }
        int gap = 4;
        int halfAvailable = Math.max(40, (width - gap) / 2 - 12);
        int minWidth = Math.min(100, halfAvailable);
        int buttonWidth = Math.max(minWidth, Math.min(halfAvailable, widest + 14));
        int left = width / 2 - buttonWidth - gap / 2;
        int right = width / 2 + gap / 2;
        int top = Math.max(38, (height - 112) / 2);
        if (top + 68 > height - 2) {
            top = Math.max(20, height - 70);
        }

        btnOverview = new GuiButton(BTN_OVERVIEW, left, top, buttonWidth, 20, "");
        btnHits = new GuiButton(BTN_HITS, right, top, buttonWidth, 20, "");
        btnTotals = new GuiButton(BTN_TOTALS, left, top + 24, buttonWidth, 20, "");
        btnTypes = new GuiButton(BTN_TYPES, right, top + 24, buttonWidth, 20, "");
        buttonList.add(btnOverview);
        buttonList.add(btnHits);
        buttonList.add(btnTotals);
        buttonList.add(btnTypes);
        buttonList.add(new GuiButton(BTN_BACK, left, top + 48, buttonWidth * 2 + gap, 20,
                I18n.format("bwinfohud.gui.summary.back")));
        updateLabels();
    }

    private void updateLabels() {
        btnOverview.displayString = I18n.format(LABEL_KEYS[0], state(cfg.summaryShowOverview));
        btnHits.displayString = I18n.format(LABEL_KEYS[1], state(cfg.summaryShowHits));
        btnTotals.displayString = I18n.format(LABEL_KEYS[2], state(cfg.summaryShowTotals));
        btnTypes.displayString = I18n.format(LABEL_KEYS[3], state(cfg.summaryShowTypes));
    }

    private static String state(boolean value) {
        return I18n.format(value ? "bwinfohud.gui.on" : "bwinfohud.gui.off");
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case BTN_OVERVIEW:
                cfg.summaryShowOverview = !cfg.summaryShowOverview;
                break;
            case BTN_HITS:
                cfg.summaryShowHits = !cfg.summaryShowHits;
                break;
            case BTN_TOTALS:
                cfg.summaryShowTotals = !cfg.summaryShowTotals;
                break;
            case BTN_TYPES:
                cfg.summaryShowTypes = !cfg.summaryShowTypes;
                break;
            case BTN_BACK:
                mc.displayGuiScreen(parent);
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
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.summary.title"),
                width / 2, 12, 0xFFFFFF);
        String hint = fontRendererObj.trimStringToWidth(
                I18n.format("bwinfohud.gui.summary.hint"), Math.max(20, width - 16));
        drawCenteredString(fontRendererObj, hint, width / 2, 24, 0xA0A0A0);
        super.drawScreen(mouseX, mouseY, partialTicks);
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
        cfg.save();
        super.onGuiClosed();
    }
}