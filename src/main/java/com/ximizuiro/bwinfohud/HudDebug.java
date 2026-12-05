package com.ximizuiro.bwinfohud;

/**
 * Temporary HUD levels used by the debug screen. The real tracker and config
 * are left alone, so closing the debug screen returns the HUD to the live game
 * state without writing a fake tier into the current session.
 */
public final class HudDebug {

    public static final int MAX_LEVEL = 20;

    private static final int[] LEVELS = new int[UpgradeParser.Type.values().length];
    private static boolean active;

    private HudDebug() {
    }

    public static void begin() {
        active = true;
        reset();
        HudAnimator.reset();
    }

    public static void end() {
        active = false;
        HudAnimator.reset();
    }

    public static boolean isActive() {
        return active;
    }

    public static int level(UpgradeParser.Type type) {
        return LEVELS[type.ordinal()];
    }

    public static void setLevel(UpgradeParser.Type type, int level) {
        LEVELS[type.ordinal()] = Math.max(0, Math.min(MAX_LEVEL, level));
    }

    public static void adjust(UpgradeParser.Type type, int delta) {
        setLevel(type, level(type) + delta);
    }

    public static void reset() {
        for (int i = 0; i < LEVELS.length; i++) {
            LEVELS[i] = 0;
        }
    }
}
