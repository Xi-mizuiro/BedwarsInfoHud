package com.ximizuiro.bwinfohud;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import java.io.IOException;
import java.util.Locale;

/**
 * Hidden debug screen for the combat log: injects synthetic hits and deaths so
 * the chat summary, timeline and CSV can be verified without playing a match.
 * Everything goes through the same recording path as real damage.
 */
public class GuiCombatDebug extends GuiScreen {

    private static final int BTN_BACK = 0;
    private static final int BTN_MELEE = 1;
    private static final int BTN_ARROW = 2;
    private static final int BTN_FALL = 3;
    private static final int BTN_COMBO = 4;
    private static final int BTN_MIXED = 5;
    private static final int BTN_MATCH = 6;
    private static final int BTN_DEATH = 7;
    private static final int BTN_CLEAR = 8;

    private final GuiScreen parent;

    private String status = "";
    private int panelTop;

    public GuiCombatDebug(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        String[] labels = {
                I18n.format("bwinfohud.gui.combatdebug.hit.melee"),
                I18n.format("bwinfohud.gui.combatdebug.hit.arrow"),
                I18n.format("bwinfohud.gui.combatdebug.hit.fall"),
                I18n.format("bwinfohud.gui.combatdebug.combo"),
                I18n.format("bwinfohud.gui.combatdebug.mixed"),
                I18n.format("bwinfohud.gui.combatdebug.match"),
                I18n.format("bwinfohud.gui.combatdebug.death"),
                I18n.format("bwinfohud.gui.combatdebug.clear")
        };
        int widest = 0;
        for (int i = 0; i < labels.length; i++) {
            widest = Math.max(widest, fontRendererObj.getStringWidth(labels[i]));
        }
        int gap = 4;
        int buttonWidth = Math.max(120, Math.min((width - gap) / 2 - 8, widest + 14));
        int left = width / 2 - buttonWidth - gap / 2;
        int right = width / 2 + gap / 2;
        panelTop = Math.max(34, (height - 154) / 2);
        int top = panelTop;

        buttonList.add(new GuiButton(BTN_MELEE, left, top, buttonWidth, 20, labels[0]));
        buttonList.add(new GuiButton(BTN_ARROW, right, top, buttonWidth, 20, labels[1]));
        buttonList.add(new GuiButton(BTN_FALL, left, top + 24, buttonWidth, 20, labels[2]));
        buttonList.add(new GuiButton(BTN_COMBO, right, top + 24, buttonWidth, 20, labels[3]));
        buttonList.add(new GuiButton(BTN_MIXED, left, top + 48, buttonWidth, 20, labels[4]));
        buttonList.add(new GuiButton(BTN_MATCH, right, top + 48, buttonWidth, 20, labels[5]));
        buttonList.add(new GuiButton(BTN_DEATH, left, top + 72, buttonWidth, 20, labels[6]));
        buttonList.add(new GuiButton(BTN_CLEAR, right, top + 72, buttonWidth, 20, labels[7]));
        buttonList.add(new GuiButton(BTN_BACK, left, top + 96, buttonWidth * 2 + gap, 20,
                I18n.format("bwinfohud.gui.combatdebug.back")));
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == BTN_BACK) {
            mc.displayGuiScreen(parent);
            return;
        }
        DamageTracker tracker = DamageTracker.get();
        if (tracker == null) {
            status = I18n.format("bwinfohud.gui.combatdebug.status.notready");
            return;
        }
        switch (button.id) {
            case BTN_MELEE:
                CombatDebug.hit(tracker, "Steve", 6.5F, CombatEvent.Source.MELEE);
                status = I18n.format("bwinfohud.gui.combatdebug.status.hit");
                break;
            case BTN_ARROW:
                CombatDebug.hit(tracker, null, 4.0F, CombatEvent.Source.ARROW);
                status = I18n.format("bwinfohud.gui.combatdebug.status.hit");
                break;
            case BTN_FALL:
                CombatDebug.hit(tracker, null, 4.0F, CombatEvent.Source.FALL);
                status = I18n.format("bwinfohud.gui.combatdebug.status.hit");
                break;
            case BTN_COMBO:
                CombatDebug.combo(tracker, "Steve", 3, 4.5F);
                status = I18n.format("bwinfohud.gui.combatdebug.status.combo");
                break;
            case BTN_MIXED:
                CombatDebug.mixed(tracker);
                status = I18n.format("bwinfohud.gui.combatdebug.status.mixed");
                break;
            case BTN_MATCH:
                CombatDebug.match(tracker, mc);
                status = I18n.format("bwinfohud.gui.combatdebug.status.match");
                break;
            case BTN_DEATH:
                status = I18n.format(tracker.debugDeath(mc)
                        ? "bwinfohud.gui.combatdebug.status.death"
                        : "bwinfohud.gui.combatdebug.status.empty");
                break;
            case BTN_CLEAR:
                tracker.debugClear();
                status = I18n.format("bwinfohud.gui.combatdebug.status.clear");
                break;
            default:
                break;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.combatdebug.title"),
                width / 2, 12, 0xFFFFFF);
        drawCenteredString(fontRendererObj, I18n.format("bwinfohud.gui.combatdebug.hint"),
                width / 2, 24, 0xA0A0A0);
        super.drawScreen(mouseX, mouseY, partialTicks);

        DamageTracker tracker = DamageTracker.get();
        if (tracker != null) {
            String count = I18n.format("bwinfohud.gui.combatdebug.count",
                    Integer.valueOf(tracker.debugHits()),
                    String.format(Locale.ROOT, "%.1f", tracker.debugDamage()));
            drawCenteredString(fontRendererObj, count, width / 2, panelTop + 128, 0xA0A0A0);
        }
        if (!status.isEmpty()) {
            drawCenteredString(fontRendererObj, status, width / 2, panelTop + 142, 0xFFFFFF);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            mc.displayGuiScreen(parent);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}