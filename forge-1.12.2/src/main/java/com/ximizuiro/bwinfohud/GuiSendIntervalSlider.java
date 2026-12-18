package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;

import java.util.Locale;

/**
 * Slider for the interval between lines of /bwih send full, 0.5 - 5.0 seconds
 * in 0.1 second steps. Drawn like {@link GuiWindowSlider}: vanilla slider
 * groove plus the 8x20 knob.
 */
public class GuiSendIntervalSlider extends FadingButton {

    public static final float MIN_SECONDS = 0.5F;
    public static final float MAX_SECONDS = 5.0F;

    private final HudConfig cfg;
    private boolean dragging;

    public GuiSendIntervalSlider(int id, int x, int y, int width, int height, HudConfig cfg) {
        super(id, x, y, width, height, "");
        this.cfg = cfg;
        this.dragging = false;
    }

    public static float snapInterval(float raw) {
        float clamped = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, raw));
        return Math.round(clamped * 10.0F) / 10.0F;
    }

    /** Maps a 0..1 slider position to a 0.1 second interval. */
    public static float intervalFor(float ratio) {
        float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
        return snapInterval(MIN_SECONDS + clamped * (MAX_SECONDS - MIN_SECONDS));
    }

    public boolean isDragging() {
        return this.dragging;
    }

    public void dragTo(int mouseX) {
        if (this.dragging) {
            updateFromMouse(mouseX);
        }
    }

    public void stopDragging() {
        if (this.dragging) {
            this.dragging = false;
            this.cfg.sendFullIntervalSeconds = snapInterval(this.cfg.sendFullIntervalSeconds);
            this.cfg.save();
        }
    }

    @Override
    protected int getHoverState(boolean mouseOver) {
        return 0;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        this.displayString = I18n.format("bwinfohud.gui.combat.sendInterval",
                String.format(Locale.ROOT, "%.1f", this.cfg.sendFullIntervalSeconds));
        super.drawButton(mc, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) {
            return;
        }
        if (this.dragging) {
            updateFromMouse(mouseX);
        }

        mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
        GlStateManager.color(1.0F, 1.0F, 1.0F, this.getAlpha());
        float ratio = (this.cfg.sendFullIntervalSeconds - MIN_SECONDS)
                / (MAX_SECONDS - MIN_SECONDS);
        int knobX = this.x + (int) (ratio * (float) (this.width - 8));
        this.drawTexturedModalRect(knobX, this.y, 0, 66, 4, this.height);
        this.drawTexturedModalRect(knobX + 4, this.y, 196, 66, 4, this.height);
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        if (super.mousePressed(mc, mouseX, mouseY)) {
            this.dragging = true;
            updateFromMouse(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        stopDragging();
    }

    private void updateFromMouse(int mouseX) {
        int travel = this.width - 8;
        if (travel <= 0) {
            return;
        }
        float ratio = (mouseX - (this.x + 4)) / (float) travel;
        this.cfg.sendFullIntervalSeconds = intervalFor(ratio);
    }
}