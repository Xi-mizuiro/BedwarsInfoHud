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
 * Draws the HUD on top of everything else (RenderGameOverlayEvent.Post, TEXT).
 *
 * Labels are static, numbers are animated by {@link HudAnimator}: the old digit
 * fades while sliding left, the new one fades in from the right moving left.
 */
public class HudRenderer {

    public static final int LINE_HEIGHT = 10;
    public static final int PADDING = 3;
    public static final int EDGE_MARGIN = 0;

    /** Rows painted by a default-font glyph; its shadow adds one more row below. */
    private static final int GLYPH_HEIGHT = 8;
    /** The advance width of every default-font glyph includes one blank column on the right. */
    private static final int GLYPH_TRAILING_BLANK = 1;
    /** Centers the 8 px glyph ink inside a 10 px line box. */
    private static final int TEXT_TOP_OFFSET = (LINE_HEIGHT - GLYPH_HEIGHT) / 2;

    private static final String ENTRY_GAP = "   ";
    private static final int SLIDE_PX = 4;

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        // ElementType.TEXT is the hook Lunar Client keeps firing for Forge HUD mods.
        if (event.getType() != RenderGameOverlayEvent.ElementType.TEXT) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        HudConfig cfg = BedwarsInfoHud.config;
        if (mc == null || cfg == null) {
            return;
        }
        if (mc.player == null || mc.fontRenderer == null) {
            return;
        }

        // Key handling lives here on purpose: Lunar Client does not always fire
        // InputEvent.KeyInputEvent, but it does render the HUD.
        handleKeys(mc, cfg);

        if (mc.gameSettings == null || mc.gameSettings.hideGUI) {
            return;
        }
        // The settings / debug screens draw their own previews.
        boolean ownPreviewScreen = mc.currentScreen instanceof GuiHudSettings
                || mc.currentScreen instanceof GuiHudDebug
                || mc.currentScreen instanceof GuiCombatDebug;
        if (!ownPreviewScreen) {
            HitHint.render(mc, event.getResolution(), cfg);
        }

        if (!cfg.enabled || ownPreviewScreen) {
            return;
        }

        List<HudText.Entry> entries = HudText.collect(mc.player, cfg);
        if (entries.isEmpty()) {
            return;
        }

        boolean vertical = cfg.layout == HudConfig.LAYOUT_VERTICAL;
        float textWidth = contentWidth(mc.fontRenderer, entries, vertical);
        float lineCount = vertical ? visibleLineCount(entries) : 1.0F;

        int[] box = geometry(event.getResolution(), cfg, textWidth, lineCount);
        drawEntries(mc.fontRenderer, cfg, entries, box[0], box[1], textWidth);
    }

    private void handleKeys(Minecraft mc, HudConfig cfg) {
        // Keys belong to the open screen (chat, inventory, settings); otherwise
        // typing the hotkey in chat would toggle the HUD.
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
    public static int[] geometry(ScaledResolution resolution, HudConfig cfg, float textWidth, float lineCount) {
        float scale = cfg.scale;
        // Keep the same layout padding whether the background is shown or not,
        // so toggling the background never shifts the HUD.
        int pad = PADDING;
        int width = boxWidth(textWidth, scale);
        int height = boxHeight(lineCount, scale);

        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        int x = clampToViewport(anchorX(cfg.anchor, screenWidth, width, 0, cfg.offsetX),
                width, screenWidth);
        int y = clampToViewport(anchorY(cfg.anchor, screenHeight, height, 0, cfg.offsetY),
                height, screenHeight);
        return new int[]{x, y, width, height, pad};
    }

    /**
     * Scaled width of the whole padded box. The last glyph's advance leaves one
     * blank column to the right of the visible ink, so trim it before padding:
     * otherwise the box looks shifted left inside its own border.
     */
    public static int boxWidth(float textWidth, float scale) {
        return Math.round((visualTextWidth(textWidth) + PADDING * 2) * scale);
    }

    /** Scaled height of the whole padded box. */
    public static int boxHeight(float lineCount, float scale) {
        return Math.round((lineCount * LINE_HEIGHT + PADDING * 2) * scale);
    }

    private static int visualTextWidth(float textWidth) {
        return Math.max(1, Math.round(textWidth) - GLYPH_TRAILING_BLANK);
    }

    /** 0/2/4 = left, 1/3 = right. */
    public static boolean isRight(int anchor) {
        return anchor == HudConfig.ANCHOR_TOP_RIGHT || anchor == HudConfig.ANCHOR_BOTTOM_RIGHT;
    }

    /** 0/1/4 = top, 2/3 = bottom. */
    public static boolean isBottom(int anchor) {
        return anchor == HudConfig.ANCHOR_BOTTOM_LEFT || anchor == HudConfig.ANCHOR_BOTTOM_RIGHT;
    }

    /** 0/2/4 = left, 1/3 = right. */
    public static int anchorX(int anchor, int screenWidth, int width, int pad, int offsetX) {
        return isRight(anchor) ? screenWidth - width - pad - offsetX : offsetX + pad;
    }

    /** 0/1/4 = top, 2/3 = bottom. */
    public static int anchorY(int anchor, int screenHeight, int height, int pad, int offsetY) {
        return isBottom(anchor) ? screenHeight - height - pad - offsetY : offsetY + pad;
    }

    /**
     * Keeps a box fully on screen (zero margin, so it may sit flush against an edge). When a left/top
     * anchored HUD grows toward the right/bottom edge, it shifts just enough
     * to stay visible instead of being clipped outside the window.
     */
    public static int clampToViewport(int pos, int size, int viewport) {
        int min = EDGE_MARGIN;
        int max = viewport - size - EDGE_MARGIN;
        if (max < min) {
            return min;
        }
        return pos < min ? min : (pos > max ? max : pos);
    }

    /**
     * Picks the nearest corner anchor for a freely dragged box, so future
     * width/height changes grow inward from the nearest screen edges.
     */
    public static int nearestCornerAnchor(int x, int y, int width, int height,
                                          int screenWidth, int screenHeight) {
        boolean right = x + width / 2 >= screenWidth / 2;
        boolean bottom = y + height / 2 >= screenHeight / 2;
        if (bottom) {
            return right ? HudConfig.ANCHOR_BOTTOM_RIGHT : HudConfig.ANCHOR_BOTTOM_LEFT;
        }
        return right ? HudConfig.ANCHOR_TOP_RIGHT : HudConfig.ANCHOR_TOP_LEFT;
    }

    public static int measureWidth(FontRenderer fontRenderer, List<HudText.Entry> entries, boolean vertical) {
        if (entries == null || entries.isEmpty()) {
            return 0;
        }
        if (vertical) {
            int max = 0;
            for (HudText.Entry entry : entries) {
                max = Math.max(max, entryWidth(fontRenderer, entry));
            }
            return max;
        }
        int gap = fontRenderer.getStringWidth(ENTRY_GAP);
        int total = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                total += gap;
            }
            total += entryWidth(fontRenderer, entries.get(i));
        }
        return total;
    }

    /**
     * Width used by the panel and the horizontal hit box. Horizontal rows grow
     * from the left edge of the new entry, so the box follows the animated
     * layout instead of snapping to the final width.
     */
    public static float contentWidth(FontRenderer fontRenderer, List<HudText.Entry> entries, boolean vertical) {
        if (vertical) {
            return measureWidth(fontRenderer, entries, true);
        }
        if (entries == null || entries.isEmpty()) {
            return 0.0F;
        }
        int gap = fontRenderer.getStringWidth(ENTRY_GAP);
        float cursor = 0.0F;
        float maxRight = 0.0F;
        for (int i = 0; i < entries.size(); i++) {
            HudText.Entry entry = entries.get(i);
            float reveal = Math.max(0.0F, Math.min(1.0F, entry.reveal));
            if (i > 0) {
                cursor += gap * reveal;
            }
            int width = entryWidth(fontRenderer, entry);
            float drawX = cursor - (1.0F - reveal) * width;
            if (reveal > 0.001F) {
                maxRight = Math.max(maxRight, drawX + width);
            }
            cursor += width * reveal;
        }
        return maxRight;
    }

    /**
     * Fractional line count so Mining / Forge can grow or collapse the panel
     * while their rows fade and slide into place.
     */
    public static float visibleLineCount(List<HudText.Entry> entries) {
        float total = 0.0F;
        if (entries != null) {
            for (HudText.Entry entry : entries) {
                total += entry.reveal;
            }
        }
        return total;
    }

    private static int entryWidth(FontRenderer fontRenderer, HudText.Entry entry) {
        HudAnimator.Frame frame = entry.frame;
        int labelWidth = fontRenderer.getStringWidth(entry.label + " ");
        int digitWidth = Math.max(fontRenderer.getStringWidth(Integer.toString(frame.from)),
                fontRenderer.getStringWidth(Integer.toString(frame.to)));
        return labelWidth + digitWidth;
    }

    /**
     * Draws all entries. (x, y) is the top left corner of the padded box.
     */
    public static void drawEntries(FontRenderer fontRenderer, HudConfig cfg, List<HudText.Entry> entries,
                                   int x, int y, float textWidth) {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        boolean vertical = cfg.layout == HudConfig.LAYOUT_VERTICAL;
        float scale = cfg.scale;
        int pad = PADDING;
        float visibleLines = vertical ? visibleLineCount(entries) : 1.0F;
        int totalWidth = boxWidth(textWidth, scale);
        int totalHeight = boxHeight(visibleLines, scale);

        // Draw the backdrop in screen pixels so it matches geometry(), the
        // settings outline and the drag hit box exactly, even at fractional scales.
        if (cfg.background) {
            Gui.drawRect(x, y, x + totalWidth, y + totalHeight, 0x60101010);
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x + pad * scale, (float) y + pad * scale, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);

        // Alpha blended text is required for the cross fade.
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        if (vertical) {
            // Use the cumulative reveal instead of the list index. When Mining
            // is inserted before an already visible Forge, this makes the Forge
            // row slide down together with Mining's entrance instead of jumping
            // to its new row immediately.
            float lineOffset = 0.0F;
            for (int i = 0; i < entries.size(); i++) {
                HudText.Entry entry = entries.get(i);
                drawEntry(fontRenderer, entry, 0,
                        TEXT_TOP_OFFSET + Math.round(lineOffset * LINE_HEIGHT), entry.reveal, true);
                lineOffset += entry.reveal;
            }
        } else {
            int gap = fontRenderer.getStringWidth(ENTRY_GAP);
            float cursor = 0.0F;
            for (int i = 0; i < entries.size(); i++) {
                HudText.Entry entry = entries.get(i);
                if (i > 0) {
                    cursor += gap * entry.reveal;
                }
                int width = entryWidth(fontRenderer, entry);
                int drawX = Math.round(cursor - (1.0F - entry.reveal) * width);
                drawEntry(fontRenderer, entry, drawX, TEXT_TOP_OFFSET, entry.reveal, false);
                cursor += width * entry.reveal;
            }
        }

        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void drawEntry(FontRenderer fontRenderer, HudText.Entry entry, int x, int y,
                                  float reveal, boolean vertical) {
        if (reveal <= 0.001F) {
            return;
        }
        int drawY = vertical ? y + Math.round((1.0F - reveal) * -LINE_HEIGHT) : y;
        int rowAlpha = clampAlpha(Math.round(reveal * 255.0F));
        String label = entry.label + " ";
        fontRenderer.drawStringWithShadow(label, x, drawY, rowAlpha << 24 | 0xAAAAAA);
        int digitX = x + fontRenderer.getStringWidth(label);

        HudAnimator.Frame frame = entry.frame;
        if (!frame.animating) {
            fontRenderer.drawStringWithShadow(Integer.toString(frame.to), digitX, drawY,
                    rowAlpha << 24 | HudText.rgbForLevel(frame.to));
            return;
        }

        // Smoothstep keeps the start and the end soft; both digits drift left.
        float t = frame.progress;
        t = t * t * (3.0F - 2.0F * t);
        int oldX = Math.round(digitX - SLIDE_PX * t);
        int newX = Math.round(digitX + SLIDE_PX * (1.0F - t));
        int oldAlpha = Math.round((1.0F - t) * reveal * 255.0F);
        int newAlpha = Math.round(t * reveal * 255.0F);

        // Mining / forge are hidden at 0, so their 0 is not a visible state:
        // fade the first real digit in, and fade the last one out, without
        // flashing a 0 at either end. Skip fully transparent sides instead of
        // clamping them up to the minimum visible alpha.
        boolean zeroEdge = entry.type == UpgradeParser.Type.MINING
                || entry.type == UpgradeParser.Type.FORGE;
        if (oldAlpha > 0 && !(zeroEdge && frame.from == 0)) {
            fontRenderer.drawStringWithShadow(Integer.toString(frame.from), oldX, drawY,
                    clampAlpha(oldAlpha) << 24 | HudText.rgbForLevel(frame.from));
        }
        if (newAlpha > 0 && !(zeroEdge && frame.to == 0)) {
            fontRenderer.drawStringWithShadow(Integer.toString(frame.to), newX, drawY,
                    clampAlpha(newAlpha) << 24 | HudText.rgbForLevel(frame.to));
        }
    }

    /**
     * FontRenderer forces alpha 0xFF when the alpha byte is below 4, so keep the
     * fade transparent-but-visible instead of turning fully opaque.
     */
    private static int clampAlpha(int alpha) {
        return Math.max(4, Math.min(255, alpha));
    }
}
