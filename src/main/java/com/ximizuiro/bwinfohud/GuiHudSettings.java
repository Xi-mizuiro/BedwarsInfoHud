package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ChatComponentText;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Simple settings screen: drag the preview to move the HUD, buttons for the rest.
 */
public class GuiHudSettings extends GuiScreen {

    private static final int PANEL_HEIGHT = 270;
    private static final long BUTTON_FADE_TIME_MS = 200L;
    private static final long RESET_CONFIRM_TIME_MS = 3000L;
    private static final long WINDOW_TOOLTIP_RESUME_DELAY_MS = 600L;
    private static final float MIN_TEXT_ALPHA = 0.02F;

    private final HudConfig cfg;
    private final GuiScreen parent;

    private FadingButton btnEnabled;
    private FadingButton btnBackground;
    private FadingButton btnAnchor;
    private FadingButton btnTracking;
    private FadingButton btnLayout;
    private FadingButton btnLabels;
    private FadingButton btnCombat;
    private FadingButton btnGlobal;
    private FadingButton btnCsv;
    private GuiScaleSlider btnScale;
    private GuiWindowSlider btnWindow;
    private GuiSendIntervalSlider btnSendInterval;
    private FadingButton btnSummary;
    private FadingButton btnModules;
    private FadingButton btnOpen;
    private FadingButton btnAliases;
    private FadingButton btnReset;
    private FadingButton btnDone;

    private boolean dragging;
    private int dragOffsetX;
    private int dragOffsetY;
    private int dragBoxWidth;
    private int dragBoxHeight;

    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;

    private int panelTop;
    private float buttonFade = 1.0F;
    private float buttonAlpha = 1.0F;
    private long lastFadeNanos;
    private boolean resetPending;
    private long resetConfirmUntil;
    private long windowTooltipHiddenUntil;
    private long sendIntervalTooltipHiddenUntil;

    public GuiHudSettings() {
        this(null);
    }

    public GuiHudSettings(GuiScreen parent) {
        this.parent = parent;
        this.cfg = BedwarsInfoHud.config;
    }

    @Override
    public void initGui() {
        buttonList.clear();

        int gap = 4;
        // English labels are longer than the Chinese ones. Grow the buttons
        // only as far as the current language actually needs, so the original
        // Chinese layout keeps its proportions.
        int minButtonWidth = 98;
        int availableWidth = Math.max(minButtonWidth, (width - gap) / 2 - 8);
        int buttonWidth = Math.max(minButtonWidth,
                Math.min(availableWidth, maxButtonLabelWidth() + 12));
        int buttonHeight = 20;
        int left = width / 2 - buttonWidth - gap / 2;
        int right = width / 2 + gap / 2;
        // Center the whole control panel vertically instead of pinning it to
        // the bottom, where it used to sit exactly on top of the HUD.
        panelTop = Math.max(28, (height - PANEL_HEIGHT) / 2);
        int top = panelTop;

        btnEnabled = new FadingButton(1, left, top, buttonWidth, buttonHeight, "");
        btnBackground = new FadingButton(2, right, top, buttonWidth, buttonHeight, "");
        btnAnchor = new FadingButton(3, left, top + 24, buttonWidth, buttonHeight, "");
        btnTracking = new FadingButton(4, right, top + 24, buttonWidth, buttonHeight, "");
        btnLayout = new FadingButton(8, left, top + 48, buttonWidth, buttonHeight, "");
        btnLabels = new FadingButton(9, right, top + 48, buttonWidth, buttonHeight, "");
        btnScale = new GuiScaleSlider(5, width / 2 - (buttonWidth * 2 + gap) / 2, top + 72,
                buttonWidth * 2 + gap, buttonHeight, cfg);
        btnCombat = new FadingButton(10, left, top + 106, buttonWidth, buttonHeight, "");
        btnGlobal = new FadingButton(14, right, top + 106, buttonWidth, buttonHeight, "");
        btnCsv = new FadingButton(11, left, top + 130, buttonWidth, buttonHeight, "");
        btnSummary = new FadingButton(13, right, top + 130, buttonWidth, buttonHeight, "");
        btnWindow = new GuiWindowSlider(12, width / 2 - (buttonWidth * 2 + gap) / 2, top + 154,
                buttonWidth * 2 + gap, buttonHeight, cfg);
        btnSendInterval = new GuiSendIntervalSlider(17, width / 2 - (buttonWidth * 2 + gap) / 2,
                top + 178, buttonWidth * 2 + gap, buttonHeight, cfg);
        btnModules = new FadingButton(16, width / 2 - (buttonWidth * 2 + gap) / 2, top + 202,
                buttonWidth * 2 + gap, buttonHeight, "");
        btnOpen = new FadingButton(15, left, top + 226, buttonWidth, buttonHeight, "");
        btnAliases = new FadingButton(18, right, top + 226, buttonWidth, buttonHeight, "");
        btnReset = new FadingButton(7, left, top + 250, buttonWidth, buttonHeight, "");
        btnDone = new FadingButton(0, right, top + 250, buttonWidth, buttonHeight, "");

        buttonList.add(btnEnabled);
        buttonList.add(btnBackground);
        buttonList.add(btnAnchor);
        buttonList.add(btnTracking);
        buttonList.add(btnLayout);
        buttonList.add(btnLabels);
        buttonList.add(btnCombat);
        buttonList.add(btnGlobal);
        buttonList.add(btnCsv);
        buttonList.add(btnModules);
        buttonList.add(btnOpen);
        buttonList.add(btnAliases);
        buttonList.add(btnReset);
        buttonList.add(btnScale);
        buttonList.add(btnWindow);
        buttonList.add(btnSendInterval);
        buttonList.add(btnSummary);
        buttonList.add(btnDone);

        buttonFade = 1.0F;
        buttonAlpha = 1.0F;
        lastFadeNanos = System.nanoTime();
        resetPending = false;
        applyButtonAlpha();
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
        btnCombat.displayString = I18n.format("bwinfohud.gui.combat", state(cfg.combatLog));
        btnGlobal.displayString = I18n.format("bwinfohud.gui.combat.global", state(cfg.globalDamageMode));
        btnCsv.displayString = I18n.format("bwinfohud.gui.combat.csv", state(cfg.combatLogFile));
        btnSummary.displayString = I18n.format("bwinfohud.gui.combat.style",
                I18n.format(summaryStyleKey(cfg.combatSummaryStyle)));
        btnOpen.displayString = I18n.format("bwinfohud.gui.combat.open");
        btnAliases.displayString = I18n.format("bwinfohud.gui.aliases.open");
        btnModules.displayString = I18n.format("bwinfohud.gui.combat.modules");
        btnReset.displayString = I18n.format(resetPending
                ? "bwinfohud.gui.reset.confirm" : "bwinfohud.gui.reset");
        btnDone.displayString = I18n.format("bwinfohud.gui.done");
    }

    /**
     * Width of the widest label any button can show in the current language.
     * Measuring every state, not just the selected one, keeps the panel from
     * jumping wider when the player cycles through a long value such as
     * "Bottom Right" or "Horizontal".
     */
    private int maxButtonLabelWidth() {
        int max = 0;
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.enabled", state(true)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.enabled", state(false)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.background", state(true)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.background", state(false)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.tracking", state(true)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.tracking", state(false)));

        for (int anchor = HudConfig.ANCHOR_TOP_LEFT; anchor <= HudConfig.ANCHOR_DEFAULT_HORIZONTAL; anchor++) {
            max = Math.max(max, buttonLabelWidth("bwinfohud.gui.anchor",
                    I18n.format("bwinfohud.gui.anchor." + anchor)));
        }
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.anchor",
                I18n.format("bwinfohud.gui.anchor.custom")));

        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.layout",
                I18n.format("bwinfohud.gui.layout.horizontal")));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.layout",
                I18n.format("bwinfohud.gui.layout.vertical")));

        for (int style = 0; style < 3; style++) {
            max = Math.max(max, buttonLabelWidth("bwinfohud.gui.labels",
                    I18n.format(labelStyleKey(style))));
        }

        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.scale", "0.3"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.scale", "3.0"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.sendInterval", "0.5"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.sendInterval", "5.0"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat", state(true)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat", state(false)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.global", state(true)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.global", state(false)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.csv", state(true)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.csv", state(false)));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.window", GuiWindowSlider.MIN_SECONDS));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.window", GuiWindowSlider.MAX_SECONDS));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.window.global"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.style",
                I18n.format(summaryStyleKey(HudConfig.SUMMARY_DETAILED))));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.style",
                I18n.format(summaryStyleKey(HudConfig.SUMMARY_COMPACT))));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.open"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.aliases.open"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.combat.modules"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.reset"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.reset.confirm"));
        max = Math.max(max, buttonLabelWidth("bwinfohud.gui.done"));
        return max;
    }

    private int buttonLabelWidth(String key, Object... args) {
        return fontRendererObj.getStringWidth(I18n.format(key, args));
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

    private String summaryStyleKey(int style) {
        return style == HudConfig.SUMMARY_COMPACT
                ? "bwinfohud.gui.combat.style.compact"
                : "bwinfohud.gui.combat.style.detailed";
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id != 7) {
            resetPending = false;
        }
        switch (button.id) {
            case 0:
                mc.displayGuiScreen(parent);
                break;
            case 1:
                cfg.enabled = !cfg.enabled;
                break;
            case 2:
                cfg.background = !cfg.background;
                break;
            case 3:
                // Snap to the chosen preset: keeping old offsets made the label and
                // the visible position disagree after the HUD had been dragged.
                cfg.anchor = (cfg.anchor + 1) % (HudConfig.ANCHOR_DEFAULT_HORIZONTAL + 1);
                cfg.customPosition = false;
                if (cfg.anchor == HudConfig.ANCHOR_DEFAULT_VERTICAL) {
                    cfg.layout = HudConfig.LAYOUT_VERTICAL;
                    cfg.offsetX = HudConfig.DEFAULT_VERTICAL_OFFSET_X;
                    cfg.offsetY = HudConfig.DEFAULT_VERTICAL_OFFSET_Y;
                } else if (cfg.anchor == HudConfig.ANCHOR_DEFAULT_HORIZONTAL) {
                    cfg.layout = HudConfig.LAYOUT_HORIZONTAL;
                    cfg.offsetX = HudConfig.DEFAULT_HORIZONTAL_OFFSET_X;
                    cfg.offsetY = HudConfig.DEFAULT_HORIZONTAL_OFFSET_Y;
                } else {
                    cfg.offsetX = 4;
                    cfg.offsetY = 4;
                }
                break;
            case 4:
                cfg.trackUpgrades = !cfg.trackUpgrades;
                if (!cfg.trackUpgrades) {
                    UpgradeTracker.reset();
                }
                break;
            case 7:
                if (!resetPending || System.currentTimeMillis() > resetConfirmUntil) {
                    resetPending = true;
                    resetConfirmUntil = System.currentTimeMillis() + RESET_CONFIRM_TIME_MS;
                    updateLabels();
                    return;
                }
                resetPending = false;
                cfg.resetToDefaults();
                if (!cfg.trackUpgrades) {
                    UpgradeTracker.reset();
                }
                break;
            case 8:
                cfg.layout = (cfg.layout + 1) % 2;
                break;
            case 9:
                cfg.labelStyle = (cfg.labelStyle + 1) % 3;
                break;
            case 10:
                cfg.combatLog = !cfg.combatLog;
                if (!cfg.combatLog) {
                    cfg.globalDamageMode = false;
                }
                break;
            case 14:
                cfg.globalDamageMode = !cfg.globalDamageMode;
                if (cfg.globalDamageMode) {
                    cfg.combatLog = true;
                }
                break;
            case 11:
                cfg.combatLogFile = !cfg.combatLogFile;
                break;
            case 13:
                cfg.combatSummaryStyle = cfg.combatSummaryStyle == HudConfig.SUMMARY_COMPACT
                        ? HudConfig.SUMMARY_DETAILED : HudConfig.SUMMARY_COMPACT;
                break;
            case 15:
                if (!CombatLogFolder.open(mc.mcDataDir) && mc.thePlayer != null) {
                    mc.thePlayer.addChatMessage(new ChatComponentText(
                            I18n.format("bwinfohud.gui.combat.open.failed")));
                }
                updateLabels();
                return;
            case 16:
                mc.displayGuiScreen(new GuiSummarySettings(this));
                return;
            case 18:
                mc.displayGuiScreen(new GuiAliasSettings(this));
                return;
            default:
                break;
        }
        cfg.save();
        DamageTracker.syncRegistration();
        updateLabels();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();

        // Guard against a lost mouse-up (alt-tab, focus change) leaving the
        // controls invisible.
        if (dragging && !Mouse.isButtonDown(0)) {
            dragging = false;
            cfg.save();
        }
        updateButtonFade();
        updateResetConfirmation();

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
        if (btnWindow != null && btnWindow.isDragging()) {
            if (Mouse.isButtonDown(0)) {
                int scaledX = Mouse.getX() * this.width / this.mc.displayWidth;
                btnWindow.dragTo(scaledX);
            } else {
                btnWindow.stopDragging();
                windowTooltipHiddenUntil = System.currentTimeMillis() + WINDOW_TOOLTIP_RESUME_DELAY_MS;
            }
        }
        if (btnSendInterval != null && btnSendInterval.isDragging()) {
            if (Mouse.isButtonDown(0)) {
                int scaledX = Mouse.getX() * this.width / this.mc.displayWidth;
                btnSendInterval.dragTo(scaledX);
            } else {
                btnSendInterval.stopDragging();
                sendIntervalTooltipHiddenUntil = System.currentTimeMillis() + WINDOW_TOOLTIP_RESUME_DELAY_MS;
            }
        }
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.title"), width / 2, 12, 0xFFFFFF);
        drawFadingCenteredString(I18n.format("bwinfohud.gui.rebind"), width / 2, 24, 0xA0A0A0);

        List<HudText.Entry> entries = HudText.collect(mc.thePlayer, cfg);
        if (entries.isEmpty()) {
            entries = HudText.previewEntries(cfg);
        }

        boolean vertical = cfg.layout == HudConfig.LAYOUT_VERTICAL;
        float textWidth = HudRenderer.contentWidth(fontRendererObj, entries, vertical);
        float lineCount = vertical ? HudRenderer.visibleLineCount(entries) : 1.0F;

        ScaledResolution resolution = new ScaledResolution(mc);
        int[] box = HudRenderer.geometry(resolution, cfg, textWidth, lineCount);
        previewX = box[0];
        previewY = box[1];
        previewWidth = box[2];
        previewHeight = box[3];

        // Controls first, HUD last: the preview is the top layer, so its click
        // target always matches what the user sees. While dragging, the
        // controls fade out underneath it.
        super.drawScreen(mouseX, mouseY, partialTicks);

        int hintY = Math.min(height - 12, panelTop + PANEL_HEIGHT + 8);
        drawFadingCenteredString(I18n.format("bwinfohud.gui.hint"), width / 2, hintY, 0xA0A0A0);

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        boolean hovered = isInside(mouseX, mouseY);
        int outline = (hovered || dragging) ? 0x80FFD24A : 0x40FFFFFF;
        drawRect(previewX - 1, previewY - 1,
                previewX + previewWidth + 1, previewY + previewHeight + 1, outline);

        HudRenderer.drawEntries(fontRendererObj, cfg, entries, previewX, previewY, textWidth);
        drawButtonTooltips(mouseX, mouseY);
    }

    /**
     * Short explanations shown while the mouse rests on settings whose effect
     * is not obvious from the label alone.
     */
    private void drawButtonTooltips(int mouseX, int mouseY) {
        if (dragging || buttonAlpha < 0.95F) {
            return;
        }
        if (btnWindow != null && (btnWindow.isDragging()
                || System.currentTimeMillis() < windowTooltipHiddenUntil)) {
            return;
        }
        if (btnSendInterval != null && (btnSendInterval.isDragging()
                || System.currentTimeMillis() < sendIntervalTooltipHiddenUntil)) {
            return;
        }
        String prefix;
        if (isOverButton(btnCsv, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.csv.tooltip";
        } else if (isOverButton(btnGlobal, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.global.tooltip";
        } else if (isOverButton(btnSummary, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.style.tooltip";
        } else if (isOverButton(btnWindow, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.window.tooltip";
        } else if (isOverButton(btnSendInterval, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.sendInterval.tooltip";
        } else if (isOverButton(btnModules, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.combat.modules.tooltip";
        } else if (isOverButton(btnTracking, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.tracking.tooltip";
        } else if (isOverButton(btnAliases, mouseX, mouseY)) {
            prefix = "bwinfohud.gui.aliases.open.tooltip";
        } else {
            return;
        }
        List<String> lines = new ArrayList<String>();
        lines.add(I18n.format(prefix + ".1"));
        lines.add(I18n.format(prefix + ".2"));
        drawHoveringText(lines, mouseX, mouseY);
    }

    private boolean isInside(int mouseX, int mouseY) {
        return mouseX >= previewX - 2 && mouseX <= previewX + previewWidth + 2
                && mouseY >= previewY - 2 && mouseY <= previewY + previewHeight + 2;
    }

    private boolean isOverResetButton(int mouseX, int mouseY) {
        return isOverButton(btnReset, mouseX, mouseY);
    }

    private boolean isOverButton(GuiButton button, int mouseX, int mouseY) {
        return button != null
                && mouseX >= button.xPosition && mouseY >= button.yPosition
                && mouseX < button.xPosition + button.width
                && mouseY < button.yPosition + button.height;
    }

    private void updateButtonFade() {
        long now = System.nanoTime();
        if (lastFadeNanos == 0L) {
            lastFadeNanos = now;
        }
        // NanoTime instead of currentTimeMillis: on Java 8 / Windows the millis
        // clock can tick in ~15.6 ms steps, which visibly coalesces frames on a
        // high-refresh display. Cap only real hitches, not normal frame times.
        long elapsedNanos = Math.max(0L, Math.min(100000000L, now - lastFadeNanos));
        lastFadeNanos = now;

        float target = dragging ? 0.0F : 1.0F;
        float step = elapsedNanos / (BUTTON_FADE_TIME_MS * 1000000.0F);
        if (buttonFade < target) {
            buttonFade = Math.min(target, buttonFade + step);
        } else if (buttonFade > target) {
            buttonFade = Math.max(target, buttonFade - step);
        }
        // Smooth start and stop instead of a linear ramp. The progress itself
        // is time based, so the easing stays consistent at any frame rate.
        buttonAlpha = buttonFade * buttonFade * (3.0F - 2.0F * buttonFade);
        applyButtonAlpha();
    }

    private void updateResetConfirmation() {
        if (resetPending && System.currentTimeMillis() > resetConfirmUntil) {
            resetPending = false;
            updateLabels();
        }
    }

    private void applyButtonAlpha() {
        for (GuiButton button : buttonList) {
            if (button instanceof FadingButton) {
                ((FadingButton) button).setAlpha(buttonAlpha);
            }
        }
    }

    /**
     * Draws a hint line with the same fade as the buttons. FontRenderer treats
     * alpha values below 4/255 as "no alpha supplied", so stop drawing before
     * that point instead of letting the line snap back to opaque.
     */
    private void drawFadingCenteredString(String text, int x, int y, int color) {
        if (buttonAlpha < MIN_TEXT_ALPHA) {
            return;
        }
        int alpha = Math.max(4, Math.min(255, (int) (buttonAlpha * 255.0F)));
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.blendFunc(770, 771);
        drawCenteredString(fontRendererObj, text, x, y, (color & 0xFFFFFF) | (alpha << 24));
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        // Hidden developer entry point: Shift + right click the Done button.
        if (mouseButton == 1 && buttonAlpha >= 0.95F && isShiftDown()
                && isOverButton(btnDone, mouseX, mouseY)) {
            mc.displayGuiScreen(new GuiHudDebug(this));
            return;
        }
        if (resetPending && mouseButton == 0 && !isOverResetButton(mouseX, mouseY)) {
            resetPending = false;
            updateLabels();
        }
        if (dragging) {
            return;
        }
        if (mouseButton == 0 && isInside(mouseX, mouseY)) {
            dragging = true;
            dragOffsetX = mouseX - previewX;
            dragOffsetY = mouseY - previewY;
            dragBoxWidth = previewWidth;
            dragBoxHeight = previewHeight;
            return;
        }
        // Controls are fading out / back in; don't let a click land on a
        // nearly invisible button.
        if (buttonAlpha < 0.95F) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private static boolean isShiftDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (btnScale != null && btnScale.isDragging()) {
            btnScale.dragTo(mouseX);
            return;
        }
        if (btnWindow != null && btnWindow.isDragging()) {
            btnWindow.dragTo(mouseX);
            return;
        }
        if (btnSendInterval != null && btnSendInterval.isDragging()) {
            btnSendInterval.dragTo(mouseX);
            return;
        }
        if (dragging) {
            ScaledResolution resolution = new ScaledResolution(mc);
            int screenWidth = resolution.getScaledWidth();
            int screenHeight = resolution.getScaledHeight();
            // previewX / dragBoxWidth now describe the padded box, so no pad term.
            int newX = HudRenderer.clampToViewport(mouseX - dragOffsetX, dragBoxWidth, screenWidth);
            int newY = HudRenderer.clampToViewport(mouseY - dragOffsetY, dragBoxHeight, screenHeight);

            // Pin the HUD to the nearest corner while dragging, so a longer
            // label or an extra row always expands inward instead of leaving
            // the screen.
            cfg.anchor = HudRenderer.nearestCornerAnchor(newX, newY, dragBoxWidth, dragBoxHeight,
                    screenWidth, screenHeight);
            if (HudRenderer.isRight(cfg.anchor)) {
                cfg.offsetX = screenWidth - newX - dragBoxWidth;
            } else {
                cfg.offsetX = newX;
            }
            if (HudRenderer.isBottom(cfg.anchor)) {
                cfg.offsetY = screenHeight - newY - dragBoxHeight;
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
        if (btnWindow != null && btnWindow.isDragging()) {
            btnWindow.stopDragging();
            windowTooltipHiddenUntil = System.currentTimeMillis() + WINDOW_TOOLTIP_RESUME_DELAY_MS;
        }
        if (btnSendInterval != null && btnSendInterval.isDragging()) {
            btnSendInterval.stopDragging();
            sendIntervalTooltipHiddenUntil = System.currentTimeMillis() + WINDOW_TOOLTIP_RESUME_DELAY_MS;
        }
        if (dragging) {
            dragging = false;
            cfg.save();
        }
        super.mouseReleased(mouseX, mouseY, state);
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
        dragging = false;
        resetPending = false;
        windowTooltipHiddenUntil = 0L;
        sendIntervalTooltipHiddenUntil = 0L;
        cfg.save();
        super.onGuiClosed();
    }
}
