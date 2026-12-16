package com.ximizuiro.bwinfohud;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.init.MobEffects;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Samples the local player's health once per tick and turns every drop into a
 * {@link CombatEvent}.
 *
 * Health is the authoritative number: the server sends it after armour,
 * protection and resistance have been applied. Sampling at the end of the tick
 * is enough because damage immunity keeps real hits at least half a second
 * apart, so two hits can never merge into one sample. Everything else (who hit
 * us, arrows, fall damage) is inferred from client state at that moment.
 */
public final class DamageTracker {

    private static final int RECENT_CAPACITY = 512;
    private static final int SUMMARY_DELAY_TICKS = 20;
    private static final int MATCH_SUMMARY_DELAY_TICKS = 5;
    private static final long RESPAWN_GRACE_MS = 15000L;

    private static DamageTracker instance;
    private static boolean registered;

    private final Map<String, CombatStats.Totals> totals = new HashMap<String, CombatStats.Totals>();
    private final ArrayDeque<CombatEvent> recent = new ArrayDeque<CombatEvent>(RECENT_CAPACITY);

    private List<CombatEvent> lastDeathEvents;
    private Map<String, CombatStats.Totals> lastDeathTotals;
    private long lastDeathTime;
    private int lastDeathWindowSeconds;
    private int lastDeathHits;
    private float lastDeathDamage;
    private boolean lastDeathSimulated;

    private CombatLog log;
    private int worldKey;
    private boolean hasWorld;
    private long lastDeathSessionMs;
    private long lastDamageMs;

    private boolean initialized;
    private float lastHealth;
    private float lastAbsorption;
    private float maxFallDistance;
    private double lastMotionX;
    private double lastMotionZ;

    private boolean dead;
    private int deathTick;
    private long deathTime;
    private boolean summaryPending;

    private volatile boolean matchEndRequested;
    private volatile boolean matchEndPending;
    private int matchEndTick;
    private volatile boolean matchActive;
    /** Totals carried across a server switch (lobby transfer) so the summary is not lost. */
    private volatile Map<String, CombatStats.Totals> carriedMatchTotals;
    private volatile int carriedMatchDueTick;

    private int tick;
    private boolean warned;
    /** Virtual health used only by debug injections, independent of the real player. */
    private float debugHealth = 20.0F;

    public DamageTracker() {
        instance = this;
    }

    public static DamageTracker get() {
        return instance;
    }

    /**
     * Registers or unregisters the tracker to match the combat review setting.
     * While combat review is off the event bus never calls us, so there is no
     * per-tick combat overhead at all.
     */
    public static void syncRegistration() {
        if (instance == null) {
            return;
        }
        HudConfig cfg = BedwarsInfoHud.config;
        boolean shouldListen = cfg == null || cfg.combatLog;
        if (shouldListen) {
            if (!registered) {
                MinecraftForge.EVENT_BUS.register(instance);
                registered = true;
            }
        } else if (registered) {
            MinecraftForge.EVENT_BUS.unregister(instance);
            registered = false;
            // Drop any half-recorded round or pending summary so re-enabling
            // combat review later starts from a clean state.
            instance.resetSession();
        }
        if (shouldListen && cfg != null && !cfg.combatLogFile && instance.log != null) {
            instance.closeLog();
        }
    }

    /**
     * Stays on the event bus while combat review is off. It only listens for
     * server joins (no tick work), so old data is still cleared on connect.
     */
    public static final class ConnectionWatcher {
        @SubscribeEvent
        public void onConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
            DamageTracker tracker = instance;
            if (tracker != null) {
                tracker.onServerConnected();
            }
        }
    }

    /**
     * Joining a server starts a fresh session, except when the previous session
     * still had unsummarised combat and the switch was a lobby transfer. In that
     * case keep a snapshot of the totals and print the match summary once the
     * new world is ready.
     */
    private void onServerConnected() {
        HudConfig cfg = BedwarsInfoHud.config;
        boolean carry = (cfg == null || cfg.combatLog)
                && (matchActive || matchEndPending || matchEndRequested)
                && CombatStats.totalDamage(totals) > 0.0F;
        Map<String, CombatStats.Totals> snapshot = carry ? copyTotals(totals) : null;
        resetSession();
        if (snapshot != null) {
            carriedMatchDueTick = tick + 10;
            carriedMatchTotals = snapshot;
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || !cfg.combatLog || event == null || event.getMessage() == null) {
            return;
        }
        String plain = UpgradeParser.stripColor(event.getMessage().getUnformattedText()).trim();
        if (plain.isEmpty() || UpgradeParser.isPlayerChat(plain)) {
            return;
        }
        if (UpgradeParser.isRoundStart(plain)) {
            // A new round starts clean even when the previous round ended without
            // a recognized end message or world change.
            if (!matchEndPending && !matchEndRequested) {
                onRoundStart();
            }
            return;
        }
        if (!matchActive || matchEndRequested || matchEndPending) {
            return;
        }
        if (UpgradeParser.isMatchEnd(plain)) {
            matchEndRequested = true;
        }
    }

    /**
     * Resets live totals at the start of a new round. If the previous round still
     * had unsummarised damage, keep a snapshot so its summary is printed without
     * leaking into the new round's death summaries.
     */
    private void onRoundStart() {
        Map<String, CombatStats.Totals> leftover = null;
        if (carriedMatchTotals == null && matchActive && CombatStats.totalDamage(totals) > 0.0F) {
            leftover = copyTotals(totals);
        }
        clearMatchState();
        if (leftover != null) {
            carriedMatchDueTick = tick + MATCH_SUMMARY_DELAY_TICKS;
            carriedMatchTotals = leftover;
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        tick++;
        consumeMatchEndRequest();
        try {
            sample();
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                System.err.println("[BedwarsInfoHud] combat tracker failed: " + t);
                t.printStackTrace();
            }
        }
        Minecraft mc = Minecraft.getMinecraft();
        processMatchEnd(mc);
        processCarriedMatch(mc);
    }

    private void consumeMatchEndRequest() {
        if (!matchEndRequested) {
            return;
        }
        matchEndRequested = false;
        scheduleMatchEnd();
    }

    private void scheduleMatchEnd() {
        if (matchEndPending || !matchActive || CombatStats.totalDamage(totals) <= 0.0F) {
            return;
        }
        matchEndPending = true;
        int due = tick + MATCH_SUMMARY_DELAY_TICKS;
        if (summaryPending) {
            due = Math.max(due, deathTick + SUMMARY_DELAY_TICKS + 2);
        }
        matchEndTick = due;
    }

    /** Prints a carried server-switch summary once the new world/chat is ready. */
    private void processCarriedMatch(Minecraft mc) {
        Map<String, CombatStats.Totals> snapshot = carriedMatchTotals;
        if (snapshot == null) {
            return;
        }
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || !cfg.combatLog) {
            carriedMatchTotals = null;
            carriedMatchDueTick = 0;
            return;
        }
        if (tick < carriedMatchDueTick) {
            return;
        }
        if (mc == null || mc.player == null || mc.world == null || mc.ingameGUI == null) {
            return;
        }
        carriedMatchTotals = null;
        carriedMatchDueTick = 0;
        CombatReport.matchSummary(mc, snapshot);
    }

    /**
     * Prints the match totals once the round-ending chat has settled. If a
     * death summary is still waiting for its one-second delay, the match
     * summary waits until right after it so the chat order stays natural.
     */
    private void processMatchEnd(Minecraft mc) {
        if (!matchEndPending) {
            return;
        }
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || !cfg.combatLog) {
            matchEndPending = false;
            matchActive = false;
            return;
        }
        if (tick < matchEndTick) {
            return;
        }
        if (summaryPending) {
            matchEndTick = Math.max(tick + 1, deathTick + SUMMARY_DELAY_TICKS + 2);
            return;
        }
        if (mc == null || mc.ingameGUI == null) {
            return;
        }
        matchEndPending = false;
        CombatReport.matchSummary(mc, totals);
        clearMatchAfterSummary();
    }

    
    private void sample() {
        Minecraft mc = Minecraft.getMinecraft();
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg != null && !cfg.combatLog) {
            closeLog();
            initialized = false;
            return;
        }
        if (mc == null || mc.player == null || mc.world == null) {
            initialized = false;
            return;
        }
        ensureSession(mc);

        EntityPlayerSP player = mc.player;
        float health = player.getHealth();
        float absorption = player.getAbsorptionAmount();
        double motionDx = player.motionX - lastMotionX;
        double motionDz = player.motionZ - lastMotionZ;

        float fall = player.fallDistance;
        maxFallDistance = fall > maxFallDistance ? fall : maxFallDistance * 0.97F;

        if (!initialized) {
            initialized = true;
            lastHealth = health;
            lastAbsorption = absorption;
            lastMotionX = player.motionX;
            lastMotionZ = player.motionZ;
            return;
        }

        float delta = (lastHealth + lastAbsorption) - (health + absorption);
        if (delta > 0.001F && !isAbsorptionExpiry(lastHealth, lastAbsorption, health, absorption,
                player.isPotionActive(MobEffects.ABSORPTION))) {
            // Effective health (hearts + absorption) keeps the timeline numbers
            // consistent with the damage value when a golden apple is active.
            handleDamage(mc, player, delta, lastHealth + lastAbsorption, health + absorption,
                    motionDx, motionDz);
        }
        lastHealth = health;
        lastAbsorption = absorption;
        lastMotionX = player.motionX;
        lastMotionZ = player.motionZ;

        long now = System.currentTimeMillis();
        if (health <= 0.0F && !dead) {
            dead = true;
            deathTime = now;
            deathTick = tick;
            summaryPending = true;
            lastDeathSessionMs = now;
            captureDeath(mc, cfg, now);
        } else if (health > 0.0F && dead && tick - deathTick > 2) {
            dead = false;
            beginNewLife();
        }

        if (summaryPending && tick - deathTick >= SUMMARY_DELAY_TICKS) {
            summaryPending = false;
            printSummary(mc);
        }
    }

    /**
     * A golden apple's absorption disappearing because its effect ran out is
     * not incoming damage. Damage that consumes absorption keeps the effect
     * active, so that case is still counted.
     */
    static boolean isAbsorptionExpiry(float previousHealth, float previousAbsorption,
                                      float health, float absorption, boolean absorptionActive) {
        return health >= previousHealth - 0.001F
                && absorption < previousAbsorption
                && !absorptionActive;
    }

    private void handleDamage(Minecraft mc, EntityPlayerSP player, float damage, float healthBefore,
                              float healthAfter, double motionDx, double motionDz) {
        long now = System.currentTimeMillis();
        lastDamageMs = now;
        CombatEvent.Source source;
        String attacker = null;
        double distance = -1.0D;
        String weapon = "";

        AttackerResolver.Candidate candidate = AttackerResolver.resolve(mc, player, motionDx, motionDz);
        if (candidate != null) {
            source = CombatEvent.Source.MELEE;
            attacker = candidate.name;
            distance = candidate.distance;
            weapon = candidate.weapon;
        } else if (projectileNear(mc, player, EntityArrow.class)) {
            source = CombatEvent.Source.ARROW;
        } else if (projectileNear(mc, player, EntityFireball.class)) {
            source = CombatEvent.Source.FIREBALL;
        } else if (projectileNear(mc, player, EntitySnowball.class)) {
            source = CombatEvent.Source.SNOWBALL;
        } else {
            source = environment(player, damage);
        }

        CombatEvent event = new CombatEvent(now, attacker, damage, healthBefore, healthAfter, distance, source, weapon);
        recordEvent(event);
    }

    /** Shared by real hits and debug injection: timeline, totals and CSV. */
    private void recordEvent(CombatEvent event) {
        recent.addLast(event);
        while (recent.size() > RECENT_CAPACITY) {
            recent.removeFirst();
        }
        CombatStats.add(totals, event);
        matchActive = true;
        // The fall signal is only valid for the landing itself; keeping it around
        // would mislabel unrelated damage a second later.
        maxFallDistance = 0.0F;
        if (isFileEnabled()) {
            int combo = 0;
            if (event.attacker != null && event.isMelee()) {
                CombatStats.Totals total = totals.get(event.attacker);
                if (total != null) {
                    combo = total.currentCombo;
                }
            }
            log().hit(event, combo);
        }
    }

    /** Fall / fire / poison / void classification when no entity attack was found. */
    private CombatEvent.Source environment(EntityPlayerSP player, float damage) {
        if (player.posY < 0.0D) {
            return CombatEvent.Source.VOID;
        }
        if (player.isInLava()) {
            return CombatEvent.Source.LAVA;
        }
        if (player.isBurning()) {
            return CombatEvent.Source.FIRE;
        }
        // Fireballs and TNT kick the player upwards; fall damage lands with no
        // vertical motion and melee hits were already attributed above.
        if (damage >= 2.0F && player.motionY > 0.35D) {
            return CombatEvent.Source.EXPLOSION;
        }
        if (player.onGround && maxFallDistance > 2.0F) {
            return CombatEvent.Source.FALL;
        }
        if (player.isPotionActive(MobEffects.POISON)) {
            return CombatEvent.Source.POISON;
        }
        if (player.isPotionActive(MobEffects.WITHER)) {
            return CombatEvent.Source.WITHER;
        }
        if (player.isInsideOfMaterial(Material.WATER) && player.getAir() <= -15) {
            return CombatEvent.Source.DROWN;
        }
        return CombatEvent.Source.UNKNOWN;
    }

    private static boolean projectileNear(Minecraft mc, EntityPlayerSP player, Class<? extends Entity> type) {
        AxisAlignedBB box = player.getEntityBoundingBox().expand(2.0D, 2.0D, 2.0D);
        List<Entity> entities = mc.world.getEntitiesWithinAABB(type, box);
        for (int i = 0; i < entities.size(); i++) {
            Entity entity = entities.get(i);
            if (entity == null || entity.isDead) {
                continue;
            }
            double dx = player.posX - entity.posX;
            double dy = (player.posY + player.getEyeHeight()) - entity.posY;
            double dz = player.posZ - entity.posZ;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq > 4.0D || distanceSq < 0.0001D) {
                continue;
            }
            // An arrow that just connected shakes for a few ticks and has already
            // lost its motion, so it still needs to count as the damage source.
            if (entity instanceof EntityArrow) {
                EntityArrow arrow = (EntityArrow) entity;
                if (arrow.arrowShake > 0 && distanceSq <= 2.25D) {
                    return true;
                }
            }
            double motionSq = entity.motionX * entity.motionX
                    + entity.motionY * entity.motionY + entity.motionZ * entity.motionZ;
            if (motionSq < 0.0025D) {
                continue;
            }
            double dot = (entity.motionX * dx + entity.motionY * dy + entity.motionZ * dz)
                    / Math.sqrt(motionSq * distanceSq);
            if (dot > 0.5D) {
                return true;
            }
        }
        return false;
    }

    private void captureDeath(Minecraft mc, HudConfig cfg, long now) {
        captureDeath(mc, cfg, now, false);
    }

    private void captureDeath(Minecraft mc, HudConfig cfg, long now, boolean simulated) {
        int seconds = cfg == null ? 10 : cfg.combatWindowSeconds;
        long since = now - seconds * 1000L;
        List<CombatEvent> snapshot = new ArrayList<CombatEvent>();
        for (CombatEvent event : recent) {
            if (event.time >= since && event.time <= now) {
                snapshot.add(event);
            }
        }
        lastDeathEvents = snapshot;
        lastDeathTime = now;
        lastDeathWindowSeconds = seconds;
        lastDeathHits = CombatStats.hitsInWindow(snapshot, since, now);
        lastDeathDamage = CombatStats.damageInWindow(snapshot, since, now);
        lastDeathTotals = copyTotals(totals);
        lastDeathSimulated = simulated;
        if (isFileEnabled()) {
            log().death(now, killerName(snapshot), lastDeathDamage, lastDeathHits, seconds,
                    CombatStats.totalDamage(lastDeathTotals));
        }
    }

    private static String killerName(List<CombatEvent> events) {
        if (events.isEmpty()) {
            return "";
        }
        CombatEvent last = events.get(events.size() - 1);
        return last.hasAttacker() ? last.attacker : "";
    }

    private void printSummary(Minecraft mc) {
        if (lastDeathEvents == null || lastDeathEvents.isEmpty()) {
            return;
        }
        HudConfig cfg = BedwarsInfoHud.config;
        CombatReport.deathSummary(mc, lastDeathEvents, lastDeathTime, lastDeathWindowSeconds,
                lastDeathTotals == null ? totals : lastDeathTotals, lastDeathSimulated,
                cfg == null ? HudConfig.SUMMARY_DETAILED : cfg.combatSummaryStyle);
    }

    private void ensureSession(Minecraft mc) {
        int key = System.identityHashCode(mc.world) * 31 + mc.world.provider.getDimension();
        if (hasWorld && key == worldKey) {
            return;
        }
        hasWorld = true;
        long now = System.currentTimeMillis();
        boolean respawn = lastDeathSessionMs > 0
                && now - lastDeathSessionMs < RESPAWN_GRACE_MS;
        // Some servers replace the world on death without ever showing a health
        // packet with 0. A world change right after a low health hit is almost
        // always that respawn, so keep the match and report the death.
        boolean missedDeath = !respawn && lastHealth > 0.0F && lastHealth <= 6.0F
                && lastDamageMs > 0L && now - lastDamageMs < 5000L;
        worldKey = key;
        if (!respawn && !missedDeath) {
            if (matchEndPending || matchEndRequested) {
                // The round already ended; preserve the totals until the
                // delayed match summary has been printed.
                initialized = false;
                maxFallDistance = 0.0F;
                return;
            }
            if (matchActive && CombatStats.totalDamage(totals) > 0.0F) {
                // Returning to the lobby / a new arena: the server may send the
                // result as a title or after the teleport, so end the match here
                // instead of silently throwing the accumulated damage away.
                scheduleMatchEnd();
                initialized = false;
                maxFallDistance = 0.0F;
                return;
            }
            clearMatchState();
            return;
        }
        if (respawn) {
            beginNewLife();
        }
        if (missedDeath) {
            dead = true;
            deathTime = now;
            deathTick = tick;
            summaryPending = true;
            lastDeathSessionMs = now;
            captureDeath(mc, BedwarsInfoHud.config, now);
        }
        initialized = false;
        maxFallDistance = 0.0F;
    }

    /**
     * A respawn starts a new life but keeps the match totals. The previous
     * death snapshot stays available for /bwih log; only the rolling timeline
     * and current combo chains must not leak into the next life.
     */
    private void beginNewLife() {
        recent.clear();
        for (CombatStats.Totals total : totals.values()) {
            total.currentCombo = 0;
            total.lastHitTime = 0L;
        }
        lastDamageMs = 0L;
        maxFallDistance = 0.0F;
    }

    /** Starts a new match: clears totals, timeline, snapshot and the current CSV file. */
    public void resetSession() {
        clearMatchState();
        lastDeathEvents = null;
        lastDeathTotals = null;
        lastDeathTime = 0L;
        lastDeathWindowSeconds = 0;
        lastDeathHits = 0;
        lastDeathDamage = 0.0F;
        lastDeathSimulated = false;
        carriedMatchTotals = null;
        carriedMatchDueTick = 0;
    }

    /**
     * Clears live match accumulation while keeping the last death snapshot and
     * any server-switch summary that is still waiting to print.
     */
    private void clearMatchState() {
        totals.clear();
        recent.clear();
        closeLog();
        initialized = false;
        dead = false;
        deathTick = -1;
        summaryPending = false;
        maxFallDistance = 0.0F;
        lastMotionX = 0.0D;
        lastMotionZ = 0.0D;
        lastDeathSessionMs = 0L;
        lastHealth = 0.0F;
        lastAbsorption = 0.0F;
        lastDamageMs = 0L;
        debugHealth = 20.0F;
        matchActive = false;
        matchEndRequested = false;
        matchEndPending = false;
        matchEndTick = 0;
    }

    /**
     * Clears per-match accumulation after the match-end summary, while keeping
     * the last death snapshot available for /bwih log until the next round.
     */
    private void clearMatchAfterSummary() {
        clearMatchState();
    }

    /** Also removes the last death snapshot, used by /bwih log clear. */
    public void clearAll() {
        resetSession();
    }

    /* ---- Debug helpers: inject synthetic hits through the real record path ---- */

    /** Records one synthetic hit at {@code time} using the current virtual health. */
    public void debugHit(long time, String attacker, float damage, CombatEvent.Source source,
                         String weapon, double distance) {
        if (damage <= 0.0F) {
            damage = 1.0F;
        }
        if (debugHealth <= 0.0F) {
            // Mimics a respawn: keep match totals, start a clean timeline.
            beginNewLife();
            debugHealth = 20.0F;
        }
        float before = debugHealth;
        float after = Math.max(0.0F, before - damage);
        debugHealth = after;
        lastDamageMs = time;
        recordEvent(new CombatEvent(time, attacker, damage, before, after, distance,
                source == null ? CombatEvent.Source.UNKNOWN : source, weapon));
    }

    /** Starts a fresh virtual life when the next debug sequence would overkill. */
    public void debugPrepareHealth(float totalDamage) {
        if (debugHealth < totalDamage || debugHealth <= 0.0F) {
            beginNewLife();
            debugHealth = Math.max(20.0F, totalDamage);
        }
    }

    /** Captures and prints the current timeline as a death summary; writes the CSV death row too. */
    public boolean debugDeath(Minecraft mc) {
        long now = Math.max(System.currentTimeMillis(), debugLastEventTime());
        captureDeath(mc, BedwarsInfoHud.config, now, true);
        if (lastDeathEvents == null || lastDeathEvents.isEmpty()) {
            return false;
        }
        printSummary(mc);
        lastDeathSessionMs = now;
        beginNewLife();
        debugHealth = 20.0F;
        return true;
    }

    /** Timestamp of the newest recorded event, used to keep debug clicks chronological. */
    public long debugLastEventTime() {
        CombatEvent last = recent.peekLast();
        return last == null ? 0L : last.time;
    }

    public void debugClear() {
        clearAll();
    }

    public int debugHits() {
        int hits = 0;
        for (CombatStats.Totals total : totals.values()) {
            hits += total.hits;
        }
        return hits;
    }

    public float debugDamage() {
        return CombatStats.totalDamage(totals);
    }

    private boolean isFileEnabled() {
        HudConfig cfg = BedwarsInfoHud.config;
        return cfg == null || cfg.combatLogFile;
    }

    private CombatLog log() {
        if (log == null) {
            log = new CombatLog(Minecraft.getMinecraft().gameDir);
        }
        return log;
    }

    private void closeLog() {
        if (log != null) {
            log.close();
            log = null;
        }
    }

    private static Map<String, CombatStats.Totals> copyTotals(Map<String, CombatStats.Totals> source) {
        Map<String, CombatStats.Totals> copy = new HashMap<String, CombatStats.Totals>();
        for (Map.Entry<String, CombatStats.Totals> entry : source.entrySet()) {
            CombatStats.Totals from = entry.getValue();
            CombatStats.Totals to = new CombatStats.Totals();
            to.hits = from.hits;
            to.damage = from.damage;
            to.longestCombo = from.longestCombo;
            to.currentCombo = from.currentCombo;
            to.lastHitTime = from.lastHitTime;
            copy.put(entry.getKey(), to);
        }
        return copy;
    }

    public List<CombatEvent> lastDeathEvents() {
        return lastDeathEvents;
    }

    public long lastDeathTime() {
        return lastDeathTime;
    }

    public int lastDeathWindowSeconds() {
        return lastDeathWindowSeconds;
    }

    public int lastDeathHits() {
        return lastDeathHits;
    }

    public float lastDeathDamage() {
        return lastDeathDamage;
    }

    public Map<String, CombatStats.Totals> totals() {
        return totals;
    }

    public Map<String, CombatStats.Totals> lastDeathTotals() {
        return lastDeathTotals;
    }

    public String logPath() {
        return log == null ? "" : log.currentPath();
    }
}