package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;

import java.util.Locale;

/**
 * Optional short hit feedback rendered at a configurable position.
 * Kept separate from the death summary: it only refreshes while hits arrive.
 */
public final class HitHint {

    private static final int PADDING_X = 4;
    private static final int PADDING_Y = 2;
    private static final int LINE_HEIGHT = 10;
    private static final int TEXT_TOP_OFFSET = PADDING_Y + (LINE_HEIGHT - 8) / 2;
    /** Matches the vanilla action-bar lifetime (60 ticks at 20 TPS). */
    private static final long DISPLAY_NANOS = 3000000000L;
    /** Default box center sits where the old action-bar line was drawn. */
    private static final int DEFAULT_CENTER_FROM_BOTTOM = 64;

    private static String activeText;
    private static int activeTextWidth;
    private static long activeUntilNanos;

    private HitHint() {
    }

    public static void show(Minecraft mc, CombatEvent event, int combo) {
        if (mc == null || event == null) {
            return;
        }
        try {
            String text = format(event, combo);
            activeText = text;
            activeTextWidth = measureTextWidth(mc.fontRendererObj, text);
            activeUntilNanos = System.nanoTime() + DISPLAY_NANOS;
        } catch (RuntimeException ignored) {
            // A malformed font/resource state must never break damage tracking.
        }
    }

    public static void clear() {
        activeText = null;
        activeTextWidth = 0;
        activeUntilNanos = 0L;
    }

    static String format(CombatEvent event, int combo) {
        if (event == null) {
            return "";
        }
        String name = label(event);
        String damage = String.format(Locale.ROOT, "%.1f", event.damage);
        if (event.isMelee() && combo >= 2) {
            return I18n.format("bwinfohud.hitHint.melee", name, Integer.valueOf(combo), damage);
        }
        return I18n.format("bwinfohud.hitHint.normal", name, damage);
    }

    public static String previewText() {
        return I18n.format("bwinfohud.hitHint.melee", "Steve", Integer.valueOf(2), "4.5");
    }

    public static int measureTextWidth(FontRenderer font, String text) {
        return font == null || text == null ? 0 : Math.max(1, font.getStringWidth(text) - 1);
    }

    static int boxWidth(int textWidth) {
        return Math.max(1, textWidth) + PADDING_X * 2;
    }

    static int boxHeight() {
        return LINE_HEIGHT + PADDING_Y * 2;
    }

    static int boxX(int screenWidth, int width, float posX) {
        int centerX = posX < 0.0F ? screenWidth / 2
                : Math.round(screenWidth * clamp01(posX));
        return clampInt(centerX - width / 2, 0, Math.max(0, screenWidth - width));
    }

    static int boxY(int screenHeight, int height, float posY) {
        int centerY = posY < 0.0F ? screenHeight - DEFAULT_CENTER_FROM_BOTTOM
                : Math.round(screenHeight * clamp01(posY));
        return clampInt(centerY - height / 2, 0, Math.max(0, screenHeight - height));
    }

    /** Pure geometry helper shared by smoke tests. */
    public static int[] position(int screenWidth, int screenHeight, int width, int height,
                                 float posX, float posY) {
        return new int[]{
                boxX(screenWidth, width, posX),
                boxY(screenHeight, height, posY)
        };
    }

    public static void drawText(FontRenderer font, String text, int boxX, int boxY) {
        if (font == null || text == null) {
            return;
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        font.drawStringWithShadow(text, boxX + PADDING_X, boxY + TEXT_TOP_OFFSET, 0xFFFFFF);
    }

    public static void render(Minecraft mc, ScaledResolution resolution, HudConfig cfg) {
        if (mc == null || cfg == null || resolution == null || !cfg.showHitHint) {
            return;
        }
        String text = currentText();
        FontRenderer font = mc.fontRendererObj;
        if (text == null || font == null) {
            return;
        }
        int textWidth = activeTextWidth > 0 ? activeTextWidth : measureTextWidth(font, text);
        int width = boxWidth(textWidth);
        int height = boxHeight();
        int x = boxX(resolution.getScaledWidth(), width, cfg.hitHintX);
        int y = boxY(resolution.getScaledHeight(), height, cfg.hitHintY);
        drawText(font, text, x, y);
    }

    private static String currentText() {
        if (activeText == null) {
            return null;
        }
        if (System.nanoTime() - activeUntilNanos >= 0L) {
            activeText = null;
            activeTextWidth = 0;
            return null;
        }
        return activeText;
    }

    private static String label(CombatEvent event) {
        if (event.hasAttacker()) {
            return event.attacker;
        }
        if (event.source.kind() == CombatEvent.Source.Kind.UNKNOWN) {
            return I18n.format("bwinfohud.combat.unknown");
        }
        return I18n.format("bwinfohud.combat.source." + event.source.id());
    }

    private static float clamp01(float value) {
        return value < 0.0F ? 0.0F : (value > 1.0F ? 1.0F : value);
    }

    private static int clampInt(int value, int min, int max) {
        return value < min ? min : (value > max ? max : value);
    }
}