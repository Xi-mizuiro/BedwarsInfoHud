package com.ximizuiro.bwinfohud;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;

/**
 * Per-entry number transition. Every level change is played as a 250 ms step;
 * a multi level jump (0 -> 2) walks through the intermediate values instead of
 * snapping to the destination.
 *
 * Times are passed in explicitly so the logic stays testable without sleeping.
 */
public final class HudAnimator {

    public static final long DURATION_MS = 250L;

    private static final Map<UpgradeParser.Type, State> STATES =
            new EnumMap<UpgradeParser.Type, State>(UpgradeParser.Type.class);

    static {
        for (UpgradeParser.Type type : UpgradeParser.Type.values()) {
            STATES.put(type, new State());
        }
    }

    private HudAnimator() {
    }

    public static long now() {
        return System.nanoTime() / 1000000L;
    }

    public static void setTarget(UpgradeParser.Type type, int target) {
        setTarget(type, target, now());
    }

    public static synchronized void setTarget(UpgradeParser.Type type, int target, long now) {
        State state = state(type);
        if (!state.initialized) {
            state.initialized = true;
            if (type == UpgradeParser.Type.MINING || type == UpgradeParser.Type.FORGE) {
                // These entries are hidden at level 0, so growing from 0 makes the
                // first appearance fade in instead of popping.
                state.settled = 0;
                state.target = 0;
            } else {
                // Do not animate the very first value after joining a world.
                state.settled = target;
                state.from = target;
                state.to = target;
                state.target = target;
                return;
            }
        }
        if (target == state.target) {
            advance(state, now);
            return;
        }

        int current = state.animating ? state.to : state.settled;
        state.pending.clear();
        int value = current;
        while (value != target) {
            value += target > value ? 1 : -1;
            state.pending.addLast(Integer.valueOf(value));
        }
        state.target = target;

        if (!state.animating) {
            Integer next = state.pending.pollFirst();
            if (next != null) {
                start(state, next.intValue(), now);
            }
        }
        advance(state, now);
    }

    public static Frame frame(UpgradeParser.Type type) {
        return frame(type, now());
    }

    public static synchronized Frame frame(UpgradeParser.Type type, long now) {
        State state = state(type);
        advance(state, now);
        if (state.animating) {
            float progress = (now - state.start) / (float) DURATION_MS;
            progress = Math.max(0.0F, Math.min(1.0F, progress));
            return new Frame(state.from, state.to, progress, true);
        }
        return new Frame(state.to, state.to, 1.0F, false);
    }

    public static boolean isAnimating(UpgradeParser.Type type) {
        return isAnimating(type, now());
    }

    public static synchronized boolean isAnimating(UpgradeParser.Type type, long now) {
        State state = state(type);
        advance(state, now);
        return state.animating;
    }

    /**
     * Row visibility for Mining / Forge. These rows are hidden at level 0, so
     * the first 0 -> 1 step doubles as their entrance animation. Other rows are
     * always fully visible.
     */
    public static float reveal(UpgradeParser.Type type) {
        return reveal(type, now());
    }

    public static synchronized float reveal(UpgradeParser.Type type, long now) {
        if (type != UpgradeParser.Type.MINING && type != UpgradeParser.Type.FORGE) {
            return 1.0F;
        }
        State state = state(type);
        advance(state, now);
        if (!state.animating) {
            // A settled Mining / Forge row at level 0 is not visible; level > 0
            // is fully visible. (The row is normally omitted at 0 anyway.)
            return state.to == 0 ? 0.0F : 1.0F;
        }
        float progress = (now - state.start) / (float) DURATION_MS;
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        float eased = smooth(progress);
        if (state.from == 0) {
            return eased;
        }
        if (state.to == 0) {
            return 1.0F - eased;
        }
        return 1.0F;
    }

    /** Drops every state; the next values snap instead of animating. */
    public static synchronized void reset() {
        for (State state : STATES.values()) {
            state.initialized = false;
            state.animating = false;
            state.settled = 0;
            state.from = 0;
            state.to = 0;
            state.target = 0;
            state.start = 0L;
            state.pending.clear();
        }
    }

    private static State state(UpgradeParser.Type type) {
        return STATES.get(type);
    }

    private static void start(State state, int level, long now) {
        state.from = state.settled;
        state.to = level;
        state.start = now;
        state.animating = true;
    }

    private static float smooth(float progress) {
        return progress * progress * (3.0F - 2.0F * progress);
    }

    private static void advance(State state, long now) {
        while (state.animating && now - state.start >= DURATION_MS) {
            state.settled = state.to;
            Integer next = state.pending.pollFirst();
            if (next == null) {
                state.animating = false;
            } else {
                state.from = state.settled;
                state.to = next.intValue();
                state.start += DURATION_MS;
            }
        }
    }

    private static final class State {
        boolean initialized;
        int settled;
        int from;
        int to;
        int target;
        long start;
        boolean animating;
        final ArrayDeque<Integer> pending = new ArrayDeque<Integer>();
    }

    /** Immutable snapshot used by the renderer. */
    public static final class Frame {
        public final int from;
        public final int to;
        public final float progress;
        public final boolean animating;

        Frame(int from, int to, float progress, boolean animating) {
            this.from = from;
            this.to = to;
            this.progress = progress;
            this.animating = animating;
        }
    }
}
