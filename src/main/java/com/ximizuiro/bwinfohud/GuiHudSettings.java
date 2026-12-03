package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.List;

/**
 * Simple settings screen: drag the preview to move the HUD, buttons for the rest.
 */
public class GuiHudSettings extends GuiScreen {

    private final HudConfig cfg;

    private GuiButton btnEnabled;
    private GuiButton btnBackground;
    private GuiButton btnAnchor;
    private GuiButton btnTracking;
    private GuiButton btnLayout;
    private GuiButton btnLabels;
    private GuiScaleSlider btnScale;
    private GuiButton btnReset;
    private GuiButton btnDone;

    private boolean dragging;
    private int dragOffsetX;
    private int dragOffsetY;
    private int dragBoxWidth;
    private int dragBoxHeight;

    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;

    public GuiHudSettings() {
        this.cfg = BedwarsInfoHud.config;
    }

    @Override
    public void initGui() {
        buttonList.clear();

        int buttonWidth = 98;
        int buttonHeight = 20;
        int gap = 4;
        int left = width / 2 - buttonWidth - gap / 2;
        int right = width / 2 + gap / 2;
        int top = height - 128;

        btnEnabled = new GuiButton(1, left, top, buttonWidth, buttonHeight, "");
        btnBackground = new GuiButton(2, right, top, buttonWidth, buttonHeight, "");
        btnAnchor = new GuiButton(3, left, top + 24, buttonWidth, buttonHeight, "");
        btnTracking = new GuiButton(4, right, top + 24, buttonWidth, buttonHeight, "");
        btnLayout = new GuiButton(8, left, top + 48, buttonWidth, buttonHeight, "");
        btnLabels = new GuiButton(9, right, top + 48, buttonWidth, buttonHeight, "");
        btnScale = new GuiScaleSlider(5, width / 2 - (buttonWidth * 2 + gap) / 2, top + 72,
                buttonWidth * 2 + gap, buttonHeight, cfg);
        btnReset = new GuiButton(7, left, top + 100, buttonWidth, buttonHeight, "");
        btnDone = new GuiButton(0, right, top + 100, buttonWidth, buttonHeight, "");

        buttonList.add(btnEnabled);
        buttonList.add(btnBackground);
        buttonList.add(btnAnchor);
        buttonList.add(btnTracking);
        buttonList.add(btnLayout);
        buttonList.add(btnLabels);
        buttonList.add(btnReset);
        buttonList.add(btnScale);
        buttonList.add(btnDone);

        updateLabels();
    }

    private void updateLabels() {
        btnEnabled.displayString = I18n.format("bwinfohud.gui.enabled", state(cfg.enabled));
        btnBackground.displayString = I18n.format("bwinfohud.gui.background", state(cfg.background));
        btnAnchor.displayString = I18n.format("bwinfohud.gui.anchor",
                cfg.customPosition
                        ? I18n.format("bwinfohud.gui.anchor.custom")
                        : I18n.format("bwinfohud.gui.anchor." + cfg.anchor));
        btnTracking.displayString = I18n.format("bwinfohud.gui.tracking", state(cfg.trackUpgrades));
        btnLayout.displayString = I18n.format("bwinfohud.gui.layout",
                I18n.format(cfg.layout == HudConfig.LAYOUT_VERTICAL
                        ? "bwinfohud.gui.layout.vertical" : "bwinfohud.gui.layout.horizontal"));
        btnLabels.displayString = I18n.format("bwinfohud.gui.labels",
                I18n.format(labelStyleKey(cfg.labelStyle)));
        btnReset.displayString = I18n.format("bwinfohud.gui.reset");
        btnDone.displayString = I18n.format("bwinfohud.gui.done");
    }

    private String state(boolean value) {
        return I18n.format(value ? "bwinfohud.gui.on" : "bwinfohud.gui.off");
    }

    private String labelStyleKey(int style) {
        switch (style) {
            case HudConfig.LABELS_SHORT:
                return "bwinfohud.gui.labels.short";
            case HudConfig.LABELS_ENGLISH:
                return "bwinfohud.gui.labels.english";
            default:
                return "bwinfohud.gui.labels.chinese";
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0:
                mc.displayGuiScreen(null);
                break;
            case 1:
                cfg.enabled = !cfg.enabled;
                break;
            case 2:
                cfg.background = !cfg.background;
                break;
            case 3:
                // Snap to the chosen corner: keeping old offsets made the label and
                // the visible position disagree after the HUD had been dragged.
                cfg.anchor = (cfg.anchor + 1) % 4;
                cfg.customPosition = false;
                cfg.offsetX = 4;
                cfg.offsetY = 4;
                break;
            case 4:
                cfg.trackUpgrades = !cfg.trackUpgrades;
                break;
            case 7:
                cfg.resetToDefaults();
                break;
            case 8:
                cfg.layout = (cfg.layout + 1) % 2;
                break;
            case 9:
                cfg.labelStyle = (cfg.labelStyle + 1) % 3;
                break;
            default:
                break;
        }
        cfg.save();
        updateLabels();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        // Poll the mouse while the slider is held: some GUI layers do not forward
        // mouseClickMove to buttons, which made the slider feel click-only.
        if (btnScale != null && btnScale.isDragging()) {
            if (Mouse.isButtonDown(0)) {
                int scaledX = Mouse.getX() * this.width / this.mc.displayWidth;
                btnScale.dragTo(scaledX);
            } else {
                btnScale.stopDragging();
            }
        }
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.title"), width / 2, 12, 0xFFFFFF);

        List<HudText.Entry> entries = HudText.collect(mc.thePlayer, cfg);
        if (entries.isEmpty()) {
            entries = HudText.previewEntries(cfg);
        }

        boolean vertical = cfg.layout == HudConfig.LAYOUT_VERTICAL;
        int textWidth = HudRenderer.measureWidth(fontRendererObj, entries, vertical);
        int lineCount = vertical ? entries.size() : 1;

        ScaledResolution resolution = new ScaledResolution(mc);
        int[] box = HudRenderer.geometry(resolution, cfg, textWidth, lineCount);
        previewX = box[0];
        previewY = box[1];
        previewWidth = box[2];
        previewHeight = box[3];

        boolean hovered = isInside(mouseX, mouseY);
        int outline = (hovered || dragging) ? 0x80FFD24A : 0x40FFFFFF;
        drawRect(previewX - 1, previewY - 1,
                previewX + previewWidth + 1, previewY + previewHeight + 1, outline);

        HudRenderer.drawEntries(fontRendererObj, cfg, entries, previewX, previewY, textWidth);

        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.hint"), width / 2, height - 144, 0xA0A0A0);

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private boolean isInside(int mouseX, int mouseY) {
        return mouseX >= previewX - 2 && mouseX <= previewX + previewWidth + 2
                && mouseY >= previewY - 2 && mouseY <= previewY + previewHeight + 2;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && isInside(mouseX, mouseY)) {
            dragging = true;
            dragOffsetX = mouseX - previewX;
            dragOffsetY = mouseY - previewY;
            dragBoxWidth = previewWidth;
            dragBoxHeight = previewHeight;
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (btnScale != null && btnScale.isDragging()) {
            btnScale.dragTo(mouseX);
            return;
        }
        if (dragging) {
            ScaledResolution resolution = new ScaledResolution(mc);
            int newX = mouseX - dragOffsetX;
            int newY = mouseY - dragOffsetY;

            // previewX / dragBoxWidth now describe the padded box, so no pad term.
            if ((cfg.anchor & 1) == 1) {
                cfg.offsetX = resolution.getScaledWidth() - newX - dragBoxWidth;
            } else {
                cfg.offsetX = newX;
            }
            if (cfg.anchor >= 2) {
                cfg.offsetY = resolution.getScaledHeight() - newY - dragBoxHeight;
            } else {
                cfg.offsetY = newY;
            }
            cfg.offsetX = Math.max(0, Math.min(4000, cfg.offsetX));
            cfg.offsetY = Math.max(0, Math.min(4000, cfg.offsetY));
            if (!cfg.customPosition) {
                cfg.customPosition = true;
                updateLabels();
            }
            return;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (btnScale != null && btnScale.isDragging()) {
            btnScale.stopDragging();
        }
        if (dragging) {
            dragging = false;
            cfg.save();
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void onGuiClosed() {
        cfg.save();
        super.onGuiClosed();
    }
}
