package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;

import java.util.Locale;

/**
 * Debug presets for the combat review feature. Synthetic hits and deaths go
 * through the same recording path as real gameplay, so the chat summary,
 * timeline and CSV can be verified without playing a match.
 */
public final class CombatDebug {

    private CombatDebug() {
    }

    /** Simulates one hit at the current time. Projectile / environment names stay empty like in real tracking. */
    public static void hit(DamageTracker tracker, String attacker, float damage,
                           CombatEvent.Source source) {
        if (tracker == null) {
            return;
        }
        CombatEvent.Source src = source == null ? CombatEvent.Source.MELEE : source;
        String name = null;
        String weapon = "";
        double distance = -1.0D;
        if (src.isMelee()) {
            name = (attacker == null || attacker.isEmpty()) ? "Steve" : attacker;
            weapon = "Diamond Sword";
            distance = 3.0D;
        } else if (src == CombatEvent.Source.ARROW) {
            weapon = "Bow";
        } else if (src == CombatEvent.Source.FIREBALL) {
            weapon = "Fire Charge";
        }
        long time = Math.max(System.currentTimeMillis(), tracker.debugLastEventTime() + 1L);
        tracker.debugHit(time, name, damage, src, weapon, distance);
    }

    /** One attacker landing consecutive melee hits just inside the combo window. */
    public static void combo(DamageTracker tracker, String attacker, int hits, float damage) {
        if (tracker == null) {
            return;
        }
        int count = Math.max(2, Math.min(10, hits));
        float each = Math.max(0.5F, Math.min(20.0F, damage));
        tracker.debugPrepareHealth(each * count);
        long base = Math.max(System.currentTimeMillis(),
                tracker.debugLastEventTime() + (count - 1) * 500L + 1L);
        String name = (attacker == null || attacker.isEmpty()) ? "Steve" : attacker;
        for (int i = count - 1; i >= 0; i--) {
            tracker.debugHit(base - i * 500L, name, each, CombatEvent.Source.MELEE,
                    "Diamond Sword", 3.0D);
        }
    }

    /** Two attackers alternating hits: every hit is its own grouping row. */
    public static void mixed(DamageTracker tracker) {
        if (tracker == null) {
            return;
        }
        tracker.debugPrepareHealth(13.0F);
        long base = Math.max(System.currentTimeMillis(), tracker.debugLastEventTime() + 1201L);
        tracker.debugHit(base - 1200L, "Steve", 3.5F, CombatEvent.Source.MELEE, "Diamond Sword", 3.0D);
        tracker.debugHit(base - 800L, "Alex", 3.0F, CombatEvent.Source.MELEE, "Iron Sword", 2.6D);
        tracker.debugHit(base - 400L, "Steve", 3.5F, CombatEvent.Source.MELEE, "Diamond Sword", 3.0D);
        tracker.debugHit(base, "Alex", 3.0F, CombatEvent.Source.MELEE, "Iron Sword", 2.6D);
    }

    /**
     * Resets the session and produces a full sample: two attackers, a projectile,
     * hits spread across 14 seconds (so the summary window filters the oldest
     * two at the default 10 s) and exactly 20.0 damage ending in death.
     */
    public static void match(DamageTracker tracker, Minecraft mc) {
        if (tracker == null) {
            return;
        }
        tracker.debugClear();
        long base = System.currentTimeMillis();
        tracker.debugHit(base - 14000L, "Steve", 3.0F, CombatEvent.Source.MELEE, "Diamond Sword", 3.1D);
        tracker.debugHit(base - 13400L, "Steve", 3.0F, CombatEvent.Source.MELEE, "Diamond Sword", 3.1D);
        tracker.debugHit(base - 9000L, "Alex", 3.5F, CombatEvent.Source.MELEE, "Iron Sword", 2.8D);
        tracker.debugHit(base - 8500L, "Alex", 3.5F, CombatEvent.Source.MELEE, "Iron Sword", 2.8D);
        tracker.debugHit(base - 8000L, "Alex", 2.5F, CombatEvent.Source.MELEE, "Iron Sword", 2.8D);
        tracker.debugHit(base - 5000L, null, 2.0F, CombatEvent.Source.ARROW, "Bow", -1.0D);
        tracker.debugHit(base - 3000L, "Steve", 1.5F, CombatEvent.Source.MELEE, "Diamond Sword", 3.1D);
        tracker.debugHit(base - 500L, "Steve", 1.0F, CombatEvent.Source.MELEE, "Diamond Sword", 3.1D);
        tracker.debugDeath(mc);
    }

    /** Maps command source names (accepts both ids and enum names). */
    public static CombatEvent.Source parseSource(String arg) {
        if (arg == null) {
            return null;
        }
        String id = arg.trim().toLowerCase(Locale.ROOT);
        for (CombatEvent.Source source : CombatEvent.Source.values()) {
            if (source.id().equals(id) || source.name().equalsIgnoreCase(id)) {
                return source;
            }
        }
        return null;
    }
}