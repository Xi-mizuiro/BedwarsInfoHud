package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

/**
 * GuiButton with a per-frame alpha, used to fade the settings controls out
 * while the HUD preview is being dragged. The vanilla draw code is copied here
 * because GuiButton.drawButton forces its colour back to fully opaque.
 */
public class FadingButton extends GuiButton {

    /**
     * FontRenderer treats alpha values below 4/255 as "no alpha supplied" and
     * forces the text back to fully opaque. Stop drawing the label before that
     * point; at 2% opacity the missing label is not visible, and this avoids a
     * one-frame white flash at the end of the fade.
     */
    private static final float MIN_TEXT_ALPHA = 0.02F;

    private float alpha = 1.0F;

    public FadingButton(int id, int x, int y, int width, int height, String text) {
        super(id, x, y, width, height, text);
    }

    public void setAlpha(float alpha) {
        this.alpha = Math.max(0.0F, Math.min(1.0F, alpha));
        this.visible = this.alpha > 0.001F;
    }

    public float getAlpha() {
        return this.alpha;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!this.visible) {
            return;
        }

        FontRenderer font = mc.fontRendererObj;
        mc.getTextureManager().bindTexture(buttonTextures);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.blendFunc(770, 771);
        GlStateManager.color(1.0F, 1.0F, 1.0F, this.alpha);

        this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width
                && mouseY < this.yPosition + this.height;
        int hoverState = this.getHoverState(this.hovered);
        this.drawTexturedModalRect(this.xPosition, this.yPosition,
                0, 46 + hoverState * 20, this.width / 2, this.height);
        this.drawTexturedModalRect(this.xPosition + this.width / 2, this.yPosition,
                200 - this.width / 2, 46 + hoverState * 20, this.width / 2, this.height);
        this.mouseDragged(mc, mouseX, mouseY);

        if (this.alpha < MIN_TEXT_ALPHA) {
            return;
        }

        int color = 14737632;
        if (this.packedFGColour != 0) {
            color = this.packedFGColour;
        } else if (!this.enabled) {
            color = 10526880;
        } else if (this.hovered) {
            color = 16777120;
        }
        int alphaByte = (int) (this.alpha * 255.0F);
        if (alphaByte < 1) {
            alphaByte = 1;
        }
        int alphaBits = alphaByte << 24;
        this.drawCenteredString(font, this.displayString,
                this.xPosition + this.width / 2,
                this.yPosition + (this.height - 8) / 2,
                color | alphaBits);
    }
}
