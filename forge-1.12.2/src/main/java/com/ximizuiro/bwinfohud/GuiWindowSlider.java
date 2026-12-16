package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;

/**
 * Slider for the death-summary window, 3 - 30 seconds in whole seconds.
 * Drawn like {@link GuiScaleSlider}: vanilla slider groove plus the 8x20 knob.
 */
public class GuiWindowSlider extends FadingButton {

    public static final int MIN_SECONDS = 3;
    public static final int MAX_SECONDS = 30;

    private final HudConfig cfg;
    private boolean dragging;

    public GuiWindowSlider(int id, int x, int y, int width, int height, HudConfig cfg) {
        super(id, x, y, width, height, "");
        this.cfg = cfg;
        this.dragging = false;
    }

    public static int snapSeconds(int raw) {
        return Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, raw));
    }

    /** Maps a 0..1 slider position to a whole number of seconds. */
    public static int secondsFor(float ratio) {
        float clamped = Math.max(0.0F, Math.min(1.0F, ratio));
        return Math.round(MIN_SECONDS + clamped * (MAX_SECONDS - MIN_SECONDS));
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
            this.cfg.combatWindowSeconds = snapSeconds(this.cfg.combatWindowSeconds);
            this.cfg.save();
        }
    }

    @Override
    protected int getHoverState(boolean mouseOver) {
        return 0;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        if (this.cfg.globalDamageMode) {
            this.displayString = I18n.format("bwinfohud.gui.combat.window.global");
        } else {
            this.displayString = I18n.format("bwinfohud.gui.combat.window", this.cfg.combatWindowSeconds);
        }
        super.drawButton(mc, mouseX, mouseY, partialTicks);
    }

    @Override
    public void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible || this.cfg.globalDamageMode) {
            return;
        }
        if (this.dragging) {
            updateFromMouse(mouseX);
        }

        mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
        GlStateManager.color(1.0F, 1.0F, 1.0F, this.getAlpha());
        float ratio = (this.cfg.combatWindowSeconds - MIN_SECONDS)
                / (float) (MAX_SECONDS - MIN_SECONDS);
        int knobX = this.x + (int) (ratio * (float) (this.width - 8));
        this.drawTexturedModalRect(knobX, this.y, 0, 66, 4, this.height);
        this.drawTexturedModalRect(knobX + 4, this.y, 196, 66, 4, this.height);
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        if (this.cfg.globalDamageMode) {
            return false;
        }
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
        this.cfg.combatWindowSeconds = secondsFor(ratio);
    }
}