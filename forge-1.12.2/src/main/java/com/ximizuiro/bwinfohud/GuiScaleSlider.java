package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;

import java.util.Locale;

/**
 * 1.8.9 style slider, rendered exactly like GuiOptionSlider (the FOV slider):
 * a normal button texture as the groove, plus the 8x20 knob sprite at
 * textures/gui/widgets.png (0,66) and (196,66). Hover never brightens the
 * button, matching vanilla sliders.
 *
 * GuiOptionSlider itself cannot be reused because it is bound to GameSettings.
 */
public class GuiScaleSlider extends FadingButton {

    public static final float MIN_SCALE = 0.3F;
    public static final float MAX_SCALE = 3.0F;

    private final HudConfig cfg;
    private boolean dragging;

    public GuiScaleSlider(int id, int x, int y, int width, int height, HudConfig cfg) {
        super(id, x, y, width, height, "");
        this.cfg = cfg;
        this.dragging = false;
    }

    public static float snapScale(float raw) {
        float clamped = Math.max(MIN_SCALE, Math.min(MAX_SCALE, raw));
        return Math.round(clamped * 10.0F) / 10.0F;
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
            this.cfg.scale = snapScale(this.cfg.scale);
            this.cfg.save();
        }
    }

    /**
     * Vanilla sliders always use the plain button state, no hover highlight.
     */
    @Override
    protected int getHoverState(boolean mouseOver) {
        return 0;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        this.displayString = I18n.format("bwinfohud.gui.scale",
                String.format(Locale.ROOT, "%.1f", this.cfg.scale));
        // GuiButton.drawButton paints the groove, then calls mouseDragged()
        // (which paints the knob) and finally the centered label.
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
        float ratio = (this.cfg.scale - MIN_SCALE) / (MAX_SCALE - MIN_SCALE);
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
        ratio = Math.max(0.0F, Math.min(1.0F, ratio));
        this.cfg.scale = snapScale(MIN_SCALE + ratio * (MAX_SCALE - MIN_SCALE));
    }
}
