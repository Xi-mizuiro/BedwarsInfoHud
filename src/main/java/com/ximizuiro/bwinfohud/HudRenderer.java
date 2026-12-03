package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.List;

/**
 * Draws the HUD on top of everything else (RenderGameOverlayEvent ALL).
 */
public class HudRenderer {

    public static final int LINE_HEIGHT = 10;
    public static final int PADDING = 3;

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        // ElementType.TEXT is the hook Lunar Client keeps firing for Forge HUD mods.
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        HudConfig cfg = BedwarsInfoHud.config;
        if (mc == null || cfg == null) {
            return;
        }
        if (mc.thePlayer == null || mc.fontRendererObj == null) {
            return;
        }

        // Key handling lives here on purpose: Lunar Client does not always fire
        // InputEvent.KeyInputEvent, but it does render the HUD.
        handleKeys(mc, cfg);

        if (!cfg.enabled) {
            return;
        }
        if (mc.gameSettings == null || mc.gameSettings.hideGUI) {
            return;
        }
        // The settings screen draws its own preview.
        if (mc.currentScreen instanceof GuiHudSettings) {
            return;
        }

        List<String> lines = HudText.build(mc.thePlayer, cfg);
        if (lines.isEmpty()) {
            return;
        }

        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, mc.fontRendererObj.getStringWidth(line));
        }

        int[] box = geometry(event.resolution, cfg, textWidth, lines.size());
        draw(mc.fontRendererObj, cfg, lines, box[0], box[1], textWidth);
    }

    private void handleKeys(Minecraft mc, HudConfig cfg) {
        // Keys belong to the open screen (chat, inventory, settings); otherwise
        // typing an 'h' or 'j' in chat would toggle the HUD.
        if (mc.currentScreen != null) {
            return;
        }
        if (BedwarsInfoHud.keyToggle != null && BedwarsInfoHud.keyToggle.isPressed()) {
            cfg.enabled = !cfg.enabled;
            cfg.save();
        }
        if (BedwarsInfoHud.keySettings != null && BedwarsInfoHud.keySettings.isPressed()) {
            mc.displayGuiScreen(new GuiHudSettings());
        }
    }

    /**
     * @return x, y of the padded box, its scaled width / height and the unscaled padding.
     */
    public static int[] geometry(ScaledResolution resolution, HudConfig cfg, int textWidth, int lineCount) {
        float scale = cfg.scale;
        int pad = cfg.background ? PADDING : 0;
        // The padding is drawn inside the scaled matrix, so it grows with the HUD.
        int width = Math.round((textWidth + pad * 2) * scale);
        int height = Math.round((lineCount * LINE_HEIGHT + pad * 2) * scale);

        int x = anchorX(cfg.anchor, resolution.getScaledWidth(), width, 0, cfg.offsetX);
        int y = anchorY(cfg.anchor, resolution.getScaledHeight(), height, 0, cfg.offsetY);
        return new int[]{x, y, width, height, pad};
    }

    /** 0/2 = left, 1/3 = right. */
    public static int anchorX(int anchor, int screenWidth, int width, int pad, int offsetX) {
        return (anchor & 1) == 1 ? screenWidth - width - pad - offsetX : offsetX + pad;
    }

    /** 0/1 = top, 2/3 = bottom. */
    public static int anchorY(int anchor, int screenHeight, int height, int pad, int offsetY) {
        return anchor >= 2 ? screenHeight - height - pad - offsetY : offsetY + pad;
    }

    /**
     * Draws the text block. (x, y) is the top left corner of the padded box.
     */
    public static void draw(FontRenderer fontRenderer, HudConfig cfg, List<String> lines,
                            int x, int y, int textWidth) {
        float scale = cfg.scale;
        int pad = cfg.background ? PADDING : 0;
        int height = lines.size() * LINE_HEIGHT;

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x + pad * scale, (float) y + pad * scale, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);

        if (cfg.background) {
            Gui.drawRect(-pad, -pad, textWidth + pad, height + pad, 0x60101010);
            Gui.drawRect(-pad, -pad, textWidth + pad, -pad + 1, 0x35FFFFFF);
            Gui.drawRect(-pad, height + pad - 1, textWidth + pad, height + pad, 0x35FFFFFF);
        }

        for (int i = 0; i < lines.size(); i++) {
            fontRenderer.drawStringWithShadow(lines.get(i), 0, i * LINE_HEIGHT, 0xFFFFFFFF);
        }

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
