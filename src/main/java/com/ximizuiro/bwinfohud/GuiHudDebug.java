package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import java.io.IOException;
import java.util.List;

/**
 * Debug-only screen for triggering upgrade animations without buying anything
 * in the real game. Values live in {@link HudDebug} and are discarded when this
 * screen closes.
 */
public class GuiHudDebug extends GuiScreen {

    private static final UpgradeParser.Type[] TYPES = {
            UpgradeParser.Type.PROTECTION,
            UpgradeParser.Type.SHARPNESS,
            UpgradeParser.Type.MINING,
            UpgradeParser.Type.FORGE
    };

    private static final int ROW_GAP = 24;
    private static final int ROW_TOP = 56;
    private static final int MINUS_BUTTON = 100;
    private static final int PLUS_BUTTON = 200;
    private static final int RESET_BUTTON = 300;
    private static final int BACK_BUTTON = 301;
    private static final int COMBAT_BUTTON = 302;

    private final GuiScreen parent;
    private final HudConfig cfg;
    /** Set while handing over to the combat debug screen, so HudDebug stays active on return. */
    private boolean childOpen;

    private int controlsLeft;
    private int controlsWidth;
    private int rowTop;

    public GuiHudDebug(GuiScreen parent) {
        this.parent = parent;
        this.cfg = BedwarsInfoHud.config;
        HudDebug.begin();
    }

    @Override
    public void initGui() {
        buttonList.clear();

        controlsWidth = Math.min(230, Math.max(160, width / 2 - 24));
        controlsLeft = width - 16 - controlsWidth;
        rowTop = ROW_TOP;

        for (int i = 0; i < TYPES.length; i++) {
            int y = rowTop + i * ROW_GAP;
            buttonList.add(new GuiButton(MINUS_BUTTON + i, controlsLeft, y, 20, 20, "-"));
            buttonList.add(new GuiButton(PLUS_BUTTON + i,
                    controlsLeft + controlsWidth - 20, y, 20, 20, "+"));
        }

        int actionWidth = Math.min(100, (controlsWidth - 8) / 2);
        int actionY = rowTop + TYPES.length * ROW_GAP + 12;
        buttonList.add(new GuiButton(RESET_BUTTON, controlsLeft, actionY, actionWidth, 20,
                I18n.format("bwinfohud.gui.debug.reset")));
        buttonList.add(new GuiButton(BACK_BUTTON, controlsLeft + controlsWidth - actionWidth,
                actionY, actionWidth, 20, I18n.format("bwinfohud.gui.debug.back")));
        buttonList.add(new GuiButton(COMBAT_BUTTON, controlsLeft, actionY + 24, controlsWidth, 20,
                I18n.format("bwinfohud.gui.combatdebug.entry")));
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id >= MINUS_BUTTON && button.id < MINUS_BUTTON + TYPES.length) {
            HudDebug.adjust(TYPES[button.id - MINUS_BUTTON], -1);
            return;
        }
        if (button.id >= PLUS_BUTTON && button.id < PLUS_BUTTON + TYPES.length) {
            HudDebug.adjust(TYPES[button.id - PLUS_BUTTON], 1);
            return;
        }
        if (button.id == RESET_BUTTON) {
            HudDebug.reset();
            return;
        }
        if (button.id == BACK_BUTTON) {
            closeDebug();
            return;
        }
        if (button.id == COMBAT_BUTTON) {
            childOpen = true;
            mc.displayGuiScreen(new GuiCombatDebug(this));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.debug.title"),
                width / 2, 12, 0xFFFFFF);
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.debug.hint"),
                width / 2, 24, 0xA0A0A0);

        drawPreview();
        drawLevels();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawPreview() {
        List<HudText.Entry> entries = HudText.collect(mc.thePlayer, cfg);
        if (entries.isEmpty()) {
            return;
        }

        boolean vertical = cfg.layout == HudConfig.LAYOUT_VERTICAL;
        float textWidth = HudRenderer.contentWidth(fontRendererObj, entries, vertical);
        float lineCount = vertical ? HudRenderer.visibleLineCount(entries) : 1.0F;
        int pad = cfg.background ? HudRenderer.PADDING : 0;
        int boxWidth = Math.round((textWidth + pad * 2) * cfg.scale);
        int boxHeight = Math.round((lineCount * HudRenderer.LINE_HEIGHT + pad * 2) * cfg.scale);
        int previewX = 16;
        int previewY = ROW_TOP;

        fontRendererObj.drawStringWithShadow(I18n.format("bwinfohud.gui.debug.preview"),
                previewX, previewY - 12, 0xA0A0A0);
        drawRect(previewX - 1, previewY - 1,
                previewX + boxWidth + 1, previewY + boxHeight + 1, 0x40FFFFFF);
        HudRenderer.drawEntries(fontRendererObj, cfg, entries, previewX, previewY, textWidth);
    }

    private void drawLevels() {
        for (int i = 0; i < TYPES.length; i++) {
            UpgradeParser.Type type = TYPES[i];
            int level = HudDebug.level(type);
            int y = rowTop + i * ROW_GAP + 6;
            fontRendererObj.drawStringWithShadow(typeName(type), controlsLeft + 28, y, 0xFFFFFF);

            String value = Integer.toString(level);
            int valueX = controlsLeft + controlsWidth - 26 - fontRendererObj.getStringWidth(value);
            fontRendererObj.drawStringWithShadow(value, valueX, y, HudText.rgbForLevel(level));
        }
    }

    private static String typeName(UpgradeParser.Type type) {
        switch (type) {
            case PROTECTION:
                return I18n.format("bwinfohud.prot");
            case SHARPNESS:
                return I18n.format("bwinfohud.sharp");
            case MINING:
                return I18n.format("bwinfohud.mining");
            case FORGE:
                return I18n.format("bwinfohud.forge");
            default:
                return type.name();
        }
    }

    private void closeDebug() {
        HudDebug.end();
        mc.displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            closeDebug();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        if (childOpen) {
            // Switching to the combat debug screen must not end the upgrade debug
            // preview; it stays active for when the player returns here.
            childOpen = false;
            return;
        }
        HudDebug.end();
        super.onGuiClosed();
    }
}
