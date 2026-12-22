package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;

import java.util.Locale;

/**
 * Optional short action-bar feedback for a recorded incoming hit.
 * Kept separate from the death summary: it only refreshes while hits arrive.
 */
public final class HitHint {

    private HitHint() {
    }

    public static void show(Minecraft mc, CombatEvent event, int combo) {
        if (mc == null || mc.ingameGUI == null || event == null) {
            return;
        }
        try {
            // 1.8.9 has no setOverlayMessage; setRecordPlaying is the action-bar slot.
            // Passing the formatted String keeps our section color codes intact.
            mc.ingameGUI.setRecordPlaying(format(event, combo), false);
        } catch (RuntimeException ignored) {
            // A malformed font/resource state must never break damage tracking.
        }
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

    private static String label(CombatEvent event) {
        if (event.hasAttacker()) {
            return event.attacker;
        }
        if (event.source.kind() == CombatEvent.Source.Kind.UNKNOWN) {
            return I18n.format("bwinfohud.combat.unknown");
        }
        return I18n.format("bwinfohud.combat.source." + event.source.id());
    }
}