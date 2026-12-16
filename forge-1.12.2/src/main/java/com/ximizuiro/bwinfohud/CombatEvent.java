package com.ximizuiro.bwinfohud;

/**
 * One damage taken event.
 *
 * The damage value is what the server actually applied (already reduced by
 * armour, protection and resistance), so it is exact. The attacker is inferred
 * on the client and may be null.
 */
public final class CombatEvent {

    public enum Source {
        MELEE("melee", Kind.PLAYER),
        ARROW("arrow", Kind.PLAYER),
        FIREBALL("fireball", Kind.PLAYER),
        SNOWBALL("snowball", Kind.PLAYER),
        EXPLOSION("explosion", Kind.ENVIRONMENT),
        FALL("fall", Kind.ENVIRONMENT),
        FIRE("fire", Kind.ENVIRONMENT),
        LAVA("lava", Kind.ENVIRONMENT),
        POISON("poison", Kind.ENVIRONMENT),
        WITHER("wither", Kind.ENVIRONMENT),
        VOID("void", Kind.ENVIRONMENT),
        DROWN("drown", Kind.ENVIRONMENT),
        UNKNOWN("unknown", Kind.UNKNOWN);

        public enum Kind {
            PLAYER,
            ENVIRONMENT,
            UNKNOWN
        }

        private final String id;
        private final Kind kind;

        Source(String id, Kind kind) {
            this.id = id;
            this.kind = kind;
        }

        public String id() {
            return id;
        }

        public Kind kind() {
            return kind;
        }

        public boolean isMelee() {
            return this == MELEE;
        }
    }

    /** Wall clock, milliseconds. */
    public final long time;
    /** Player name, or null when the source is unknown / environmental. */
    public final String attacker;
    /** Positive health points removed by this event. */
    public final float damage;
    /** Effective health before the hit: health + absorption. */
    public final float healthBefore;
    /** Effective health after the hit: health + absorption. */
    public final float healthAfter;
    /** Distance to the attacker in blocks, or -1 when unknown. */
    public final double distance;
    public final Source source;
    /** Attacker's held item, already stripped of formatting codes; may be empty. */
    public final String weapon;

    public CombatEvent(long time, String attacker, float damage, float healthBefore, float healthAfter,
                       double distance, Source source, String weapon) {
        this.time = time;
        this.attacker = attacker;
        this.damage = damage;
        this.healthBefore = healthBefore;
        this.healthAfter = healthAfter;
        this.distance = distance;
        this.source = source == null ? Source.UNKNOWN : source;
        this.weapon = weapon == null ? "" : weapon;
    }

    public boolean hasAttacker() {
        return attacker != null && source.kind() == Source.Kind.PLAYER;
    }

    /** True for melee hits, which are the only hits that form a combo. */
    public boolean isMelee() {
        return source == Source.MELEE;
    }
}