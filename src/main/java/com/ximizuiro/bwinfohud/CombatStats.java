package com.ximizuiro.bwinfohud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure combat math: combos, window totals and per attacker aggregation.
 * No Minecraft types here so the smoke test can cover every rule.
 */
public final class CombatStats {

    /** Damage immunity lasts 10 ticks, so real combos land every ~0.5s. */
    public static final long COMBO_GAP_MS = 650L;

    public static final String KEY_ENVIRONMENT = "#env";
    public static final String KEY_UNKNOWN = "#unknown";
    public static final String KEY_SOURCE_PREFIX = "#source.";

    private CombatStats() {
    }

    /** Running totals for one attacker (or for the environment / unknown buckets). */
    public static final class Totals {
        public int hits;
        public float damage;
        public int longestCombo;
        public int currentCombo;
        public long lastHitTime;
    }

    /** The longest chain of melee hits from a single attacker inside a window. */
    public static final class Combo {
        public final String attacker;
        public final int hits;
        public final long durationMs;
        public final float damage;
        /** Index of the first / last event inside the list passed to the scan. */
        public final int firstIndex;
        public final int lastIndex;

        Combo(String attacker, int hits, long durationMs, float damage, int firstIndex, int lastIndex) {
            this.attacker = attacker;
            this.hits = hits;
            this.durationMs = durationMs;
            this.damage = damage;
            this.firstIndex = firstIndex;
            this.lastIndex = lastIndex;
        }
    }

    /** One row of the "who hit me the most" table. */
    public static final class Tally {
        public final String name;
        public final int hits;
        public final float damage;
        public final int longestCombo;

        Tally(String name, int hits, float damage, int longestCombo) {
            this.name = name;
            this.hits = hits;
            this.damage = damage;
            this.longestCombo = longestCombo;
        }
    }

    /** One row of the damage-type breakdown (melee, arrow, fall, ...). */
    public static final class SourceTally {
        public final CombatEvent.Source source;
        public final int hits;
        public final float damage;

        SourceTally(CombatEvent.Source source, int hits, float damage) {
            this.source = source;
            this.hits = hits;
            this.damage = damage;
        }
    }

    /** Compact overview of one fight / life, computed from the recorded hits. */
    public static final class Overview {
        public final int hits;
        public final float damage;
        public final float maxHit;
        public final long durationMs;
        public final float dps;

        Overview(int hits, float damage, float maxHit, long durationMs, float dps) {
            this.hits = hits;
            this.damage = damage;
            this.maxHit = maxHit;
            this.durationMs = durationMs;
            this.dps = dps;
        }
    }

    public static Overview overview(List<CombatEvent> events, long since, long until) {
        if (events == null || events.isEmpty()) {
            return null;
        }
        int hits = 0;
        float damage = 0.0F;
        float maxHit = 0.0F;
        long first = Long.MAX_VALUE;
        for (int i = 0; i < events.size(); i++) {
            CombatEvent event = events.get(i);
            if (event.time < since || event.time > until) {
                continue;
            }
            hits++;
            damage += event.damage;
            if (event.damage > maxHit) {
                maxHit = event.damage;
            }
            if (event.time < first) {
                first = event.time;
            }
        }
        if (hits == 0) {
            return null;
        }
        long durationMs = Math.max(0L, until - first);
        double seconds = Math.max(0.1D, durationMs / 1000.0D);
        return new Overview(hits, damage, maxHit, durationMs, (float) (damage / seconds));
    }

    /** Damage grouped by source type, sorted by damage (descending). */
    public static List<SourceTally> sourceTallies(List<CombatEvent> events, long since, long until) {
        List<SourceTally> rows = new ArrayList<SourceTally>();
        if (events == null || events.isEmpty()) {
            return rows;
        }
        CombatEvent.Source[] sources = CombatEvent.Source.values();
        int[] hits = new int[sources.length];
        float[] damage = new float[sources.length];
        for (int i = 0; i < events.size(); i++) {
            CombatEvent event = events.get(i);
            if (event.time < since || event.time > until) {
                continue;
            }
            int index = event.source.ordinal();
            hits[index]++;
            damage[index] += event.damage;
        }
        for (int i = 0; i < sources.length; i++) {
            if (damage[i] > 0.0F) {
                rows.add(new SourceTally(sources[i], hits[i], damage[i]));
            }
        }
        Collections.sort(rows, new Comparator<SourceTally>() {
            @Override
            public int compare(SourceTally a, SourceTally b) {
                if (a.damage == b.damage) {
                    if (a.hits == b.hits) {
                        return a.source.ordinal() - b.source.ordinal();
                    }
                    return b.hits - a.hits;
                }
                return a.damage > b.damage ? -1 : 1;
            }
        });
        return rows;
    }

    /** Longest melee combo by a single attacker between {@code since} and {@code until}. */
    public static Combo longestMeleeCombo(List<CombatEvent> events, long since, long until) {
        if (events == null || events.isEmpty()) {
            return null;
        }
        Map<String, Chain> chains = new HashMap<String, Chain>();
        Combo best = null;
        String lastKey = null;
        for (int i = 0; i < events.size(); i++) {
            CombatEvent event = events.get(i);
            if (event.time < since || event.time > until) {
                continue;
            }
            String key = keyOf(event);
            if (!key.equals(lastKey)) {
                // Any other source in between breaks the previous chain: a combo
                // means uninterrupted hits from the same attacker.
                chains.clear();
                lastKey = key;
            }
            if (!event.isMelee() || event.attacker == null) {
                continue;
            }
            Chain chain = chains.get(event.attacker);
            if (chain != null && event.time - chain.last <= COMBO_GAP_MS) {
                chain.hits++;
                chain.damage += event.damage;
                chain.last = event.time;
            } else {
                chain = new Chain(event.time, event.damage, i);
                chains.put(event.attacker, chain);
            }
            if (best == null || chain.hits > best.hits
                    || (chain.hits == best.hits && chain.damage > best.damage)) {
                best = new Combo(event.attacker, chain.hits, chain.last - chain.start, chain.damage,
                        chain.startIndex, i);
            }
        }
        return best;
    }

    public static int hitsInWindow(List<CombatEvent> events, long since, long until) {
        int hits = 0;
        if (events != null) {
            for (int i = 0; i < events.size(); i++) {
                long time = events.get(i).time;
                if (time >= since && time <= until) {
                    hits++;
                }
            }
        }
        return hits;
    }

    public static float damageInWindow(List<CombatEvent> events, long since, long until) {
        float damage = 0.0F;
        if (events != null) {
            for (int i = 0; i < events.size(); i++) {
                CombatEvent event = events.get(i);
                if (event.time >= since && event.time <= until) {
                    damage += event.damage;
                }
            }
        }
        return damage;
    }

    /** Per attacker totals inside a window, sorted by damage (descending). */
    public static List<Tally> tallies(List<CombatEvent> events, long since, long until) {
        Map<String, Chain> chains = new HashMap<String, Chain>();
        Map<String, Totals> totals = new HashMap<String, Totals>();
        String lastKey = null;
        if (events != null) {
            for (int i = 0; i < events.size(); i++) {
                CombatEvent event = events.get(i);
                if (event.time < since || event.time > until) {
                    continue;
                }
                String key = keyOf(event);
                if (!key.equals(lastKey)) {
                    chains.clear();
                    lastKey = key;
                }
                if (!event.hasAttacker()) {
                    continue;
                }
                Totals total = totals.get(event.attacker);
                if (total == null) {
                    total = new Totals();
                    totals.put(event.attacker, total);
                }
                total.hits++;
                total.damage += event.damage;
                if (event.isMelee()) {
                    Chain chain = chains.get(event.attacker);
                    if (chain != null && event.time - chain.last <= COMBO_GAP_MS) {
                        chain.hits++;
                        chain.last = event.time;
                    } else {
                        chain = new Chain(event.time, 0.0F, i);
                        chains.put(event.attacker, chain);
                    }
                    if (chain.hits > total.longestCombo) {
                        total.longestCombo = chain.hits;
                    }
                }
            }
        }
        List<Tally> rows = new ArrayList<Tally>();
        for (Map.Entry<String, Totals> entry : totals.entrySet()) {
            Totals total = entry.getValue();
            rows.add(new Tally(entry.getKey(), total.hits, total.damage, total.longestCombo));
        }
        sortByDamage(rows);
        return rows;
    }

    /** Folds one event into the session totals. */
    public static void add(Map<String, Totals> totals, CombatEvent event) {
        if (totals == null || event == null) {
            return;
        }
        String key = keyOf(event);
        for (Map.Entry<String, Totals> entry : totals.entrySet()) {
            if (!entry.getKey().equals(key)) {
                entry.getValue().currentCombo = 0;
            }
        }
        Totals total = totals.get(key);
        if (total == null) {
            total = new Totals();
            totals.put(key, total);
        }
        total.hits++;
        total.damage += event.damage;
        if (event.isMelee()) {
            if (total.lastHitTime > 0 && event.time - total.lastHitTime <= COMBO_GAP_MS) {
                total.currentCombo++;
            } else {
                total.currentCombo = 1;
            }
            total.lastHitTime = event.time;
            if (total.currentCombo > total.longestCombo) {
                total.longestCombo = total.currentCombo;
            }
        }
    }

    public static List<Tally> sortedTotals(Map<String, Totals> totals) {
        List<Tally> rows = new ArrayList<Tally>();
        if (totals != null) {
            for (Map.Entry<String, Totals> entry : totals.entrySet()) {
                String key = entry.getKey();
                if (isBucketKey(key)) {
                    continue;
                }
                Totals total = entry.getValue();
                rows.add(new Tally(key, total.hits, total.damage, total.longestCombo));
            }
        }
        sortByDamage(rows);
        return rows;
    }

    public static float totalDamage(Map<String, Totals> totals) {
        float damage = 0.0F;
        if (totals != null) {
            for (Totals total : totals.values()) {
                damage += total.damage;
            }
        }
        return damage;
    }

    public static int totalHits(Map<String, Totals> totals) {
        int hits = 0;
        if (totals != null) {
            for (Totals total : totals.values()) {
                hits += total.hits;
            }
        }
        return hits;
    }

    public static float bucketDamage(Map<String, Totals> totals, String key) {
        Totals total = totals == null ? null : totals.get(key);
        return total == null ? 0.0F : total.damage;
    }

    /** Bucket name used for combo chaining: player name, environment or source. */
    static String keyOf(CombatEvent event) {
        if (event.hasAttacker()) {
            return event.attacker;
        }
        if (event.source.kind() == CombatEvent.Source.Kind.ENVIRONMENT) {
            return KEY_ENVIRONMENT;
        }
        if (event.source.kind() == CombatEvent.Source.Kind.UNKNOWN) {
            return KEY_UNKNOWN;
        }
        // Projectiles still cannot be tied to a shooter on the client, but their
        // damage should be bucketed as "arrow"/"fireball"/"snowball" instead of
        // silently being folded into "unknown".
        return KEY_SOURCE_PREFIX + event.source.id();
    }

    /** Internal aggregation buckets (environment, unknown, projectile types). */
    public static boolean isBucketKey(String key) {
        return key != null && key.startsWith("#");
    }

    private static void sortByDamage(List<Tally> rows) {
        Collections.sort(rows, new Comparator<Tally>() {
            @Override
            public int compare(Tally a, Tally b) {
                if (a.damage == b.damage) {
                    return a.name.compareToIgnoreCase(b.name);
                }
                return a.damage > b.damage ? -1 : 1;
            }
        });
    }

    /** Mutable chain used while scanning a sorted event list. */
    private static final class Chain {
        final long start;
        final int startIndex;
        long last;
        int hits = 1;
        float damage;

        Chain(long time, float damage, int startIndex) {
            this.start = time;
            this.startIndex = startIndex;
            this.last = time;
            this.damage = damage;
        }
    }
}