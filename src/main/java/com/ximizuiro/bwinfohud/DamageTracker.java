package com.ximizuiro.bwinfohud;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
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
    private static final int HEAL_DEATH_CONFIRM_TICKS = SUMMARY_DELAY_TICKS;
    private static final int MATCH_SUMMARY_DELAY_TICKS = 5;
    private static final long VICTORY_CHAT_WINDOW_MS = 3000L;
    private static final long RESPAWN_GRACE_MS = 15000L;
    private static final long MISSED_DEATH_DAMAGE_GRACE_MS = 10000L;
    private static final double TELEPORT_DEATH_DISTANCE_SQ = 16.0D * 16.0D;

    private static final long PUBLIC_SEND_COOLDOWN_NS = 3000000000L;
    // Safety fallback only: normally the notice waits for the final line's chat
    // echo and is then printed on the next client tick, after that echo has been
    // rendered. Keep this longer than the maximum send interval plus server echo
    // latency so the completion notice can never appear above the last line.
    private static final long PUBLIC_SEND_DONE_FALLBACK_NS = 8000000000L;

    public static final int SEND_OK = 0;
    public static final int SEND_FULL_STARTED = 1;
    public static final int SEND_EMPTY = 2;
    public static final int SEND_NOT_READY = 3;
    public static final int SEND_BUSY = 4;
    public static final int SEND_COOLDOWN = 5;
    public static final int SEND_FAILED = 6;

    private static DamageTracker instance;
    private static boolean registered;
    private static boolean registeredGlobalMode;

    private final Map<String, CombatStats.Totals> totals = new HashMap<String, CombatStats.Totals>();
    private final ArrayDeque<CombatEvent> recent = new ArrayDeque<CombatEvent>(RECENT_CAPACITY);
    private final ArrayDeque<String> publicChatQueue = new ArrayDeque<String>();
    private String publicChatSendPrefix = "";
    private long nextPublicChatSendNanos;
    private long lastPublicChatSendNanos;
    private boolean hasPublicChatSend;
    private int publicChatTotalLines;
    private boolean publicChatDonePending;
    /** Final line echo seen; finish on the next tick after that echo is rendered. */
    private boolean publicChatDoneReady;
    private String publicChatDoneLine;
    private String publicChatDoneLineNoPrefix;
    private int lastPublicSendTotal;

    private List<CombatEvent> lastDeathEvents;
    private Map<String, CombatStats.Totals> lastDeathTotals;
    private long lastDeathTime;
    private int lastDeathWindowSeconds;
    private int lastDeathHits;
    private float lastDeathDamage;
    private boolean lastDeathSimulated;
    private boolean lastDeathGlobal;
    /** Remaining effective health when the lethal drop was never sampled; -1 when observed. */
    private float lastDeathEndHealth = -1.0F;

    private CombatLog log;
    private int worldKey;
    private boolean hasWorld;
    private long lastDeathSessionMs;
    private long lastDamageMs;

    private boolean initialized;
    private float lastHealth;
    private float lastAbsorption;
    private float maxFallDistance;
    private EntityPlayerSP lastPlayer;
    private double lastMotionX;
    private double lastMotionZ;
    private double lastPosX;
    private double lastPosY;
    private double lastPosZ;
    private boolean hasLastPos;
    private boolean wasSpectator;

    private boolean dead;
    private int deathTick;
    private long deathTime;
    private boolean summaryPending;
    private long lastVictoryChatMs;
    private boolean pendingHealDeath;
    private int pendingHealTick;
    private long pendingHealTime;
    private float pendingHealHealthBefore;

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
        boolean wantGlobal = isGlobalMode(cfg);
        if (shouldListen) {
            if (!registered) {
                MinecraftForge.EVENT_BUS.register(instance);
                registered = true;
                registeredGlobalMode = wantGlobal;
            } else if (registeredGlobalMode != wantGlobal) {
                // Switching between Bedwars mode and global PvP mode must not
                // mix the previous match/life state into the new mode.
                instance.resetSession();
                registeredGlobalMode = wantGlobal;
            }
        } else if (registered) {
            MinecraftForge.EVENT_BUS.unregister(instance);
            registered = false;
            registeredGlobalMode = false;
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
        boolean carry = !isGlobalMode(cfg) && (cfg == null || cfg.combatLog)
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
        if (publicChatDonePending && !publicChatDoneReady && publicChatDoneLine != null
                && event != null && event.message != null) {
            String echo = UpgradeParser.stripColor(event.message.getUnformattedText()).trim();
            String doneLine = UpgradeParser.stripColor(publicChatDoneLine).trim();
            String doneLineNoPrefix = publicChatDoneLineNoPrefix == null
                    ? "" : UpgradeParser.stripColor(publicChatDoneLineNoPrefix).trim();
            if ((!doneLine.isEmpty() && echo.contains(doneLine))
                    || (!doneLineNoPrefix.isEmpty() && echo.contains(doneLineNoPrefix))) {
                // Forge posts this event before the incoming chat line is added
                // to GuiNewChat. Printing here would place the completion notice
                // above the final summary line, so defer it to the next tick.
                publicChatDoneReady = true;
            }
        }
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || !cfg.combatLog || event == null || event.message == null) {
            return;
        }
        String plain = UpgradeParser.stripColor(event.message.getUnformattedText()).trim();
        if (plain.isEmpty()) {
            return;
        }
        if (cfg.globalDamageMode) {
            String username = Minecraft.getMinecraft().getSession() == null
                    ? null : Minecraft.getMinecraft().getSession().getUsername();
            if (UpgradeParser.isVictoryMessage(plain, username)) {
                lastVictoryChatMs = System.currentTimeMillis();
                if (pendingHealDeath) {
                    resetLifeWithoutDeath();
                }
            }
            return;
        }
        if (UpgradeParser.isPlayerChat(plain)) {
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
        processPublicChatQueue(mc);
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
        if (mc == null || mc.thePlayer == null || mc.theWorld == null || mc.ingameGUI == null) {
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
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            initialized = false;
            return;
        }
        ensureSession(mc);

        EntityPlayerSP player = mc.thePlayer;
        float health = player.getHealth();
        float absorption = player.getAbsorptionAmount();
        double motionDx = player.motionX - lastMotionX;
        double motionDz = player.motionZ - lastMotionZ;

        float fall = player.fallDistance;
        maxFallDistance = fall > maxFallDistance ? fall : maxFallDistance * 0.97F;

        boolean global = isGlobalMode(cfg);
        long now = System.currentTimeMillis();

        if (!initialized) {
            initialized = true;
            lastHealth = health;
            lastAbsorption = absorption;
            lastMotionX = player.motionX;
            lastMotionZ = player.motionZ;
            lastPosX = player.posX;
            lastPosY = player.posY;
            lastPosZ = player.posZ;
            hasLastPos = true;
            wasSpectator = player.isSpectator();
            lastPlayer = player;
            return;
        }

        if (global && dead && health > 0.0F) {
            // Respawning (or leaving the spectator-like death state) starts the
            // next measurement life. The captured death snapshot is kept.
            dead = false;
            beginNewLife();
            lastHealth = health;
            lastAbsorption = absorption;
            lastMotionX = player.motionX;
            lastMotionZ = player.motionZ;
            lastPosX = player.posX;
            lastPosY = player.posY;
            lastPosZ = player.posZ;
            hasLastPos = true;
            wasSpectator = player.isSpectator();
            lastPlayer = player;
        }

        if (global && pendingHealDeath) {
            boolean hardDeath = health <= 0.0F || mc.currentScreen instanceof GuiGameOver
                    || (player.isSpectator() && !wasSpectator)
                    || (lastPlayer != null && lastPlayer != player);
            if (hasRecentVictory(now) && !hardDeath) {
                resetLifeWithoutDeath();
            } else if (hardDeath) {
                confirmPendingHealDeath(mc, cfg);
            } else if (health + absorption < lastHealth + lastAbsorption - 0.001F) {
                // New damage while the full heal is still unconfirmed means the
                // player is alive again; treat that heal as a silent new-life reset.
                resetLifeWithoutDeath();
            } else if (tick - pendingHealTick >= HEAL_DEATH_CONFIRM_TICKS) {
                confirmPendingHealDeath(mc, cfg);
            }
        }

        float previousHealth = lastHealth;
        float previousAbsorption = lastAbsorption;
        float delta = (lastHealth + lastAbsorption) - (health + absorption);
        if (!(global && dead) && delta > 0.001F && !isAbsorptionExpiry(lastHealth, lastAbsorption,
                health, absorption, player.isPotionActive(Potion.absorption))) {
            // Effective health (hearts + absorption) keeps the timeline numbers
            // consistent with the damage value when a golden apple is active.
            handleDamage(mc, player, delta, lastHealth + lastAbsorption, health + absorption,
                    motionDx, motionDz);
        }
        lastHealth = health;
        lastAbsorption = absorption;
        lastMotionX = player.motionX;
        lastMotionZ = player.motionZ;

        if (global) {
            checkGlobalDeath(mc, player, cfg, previousHealth, previousAbsorption, health, now);
        } else {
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
        }

        if (summaryPending && tick - deathTick >= SUMMARY_DELAY_TICKS) {
            summaryPending = false;
            printSummary(mc);
        }

        lastPosX = player.posX;
        lastPosY = player.posY;
        lastPosZ = player.posZ;
        hasLastPos = true;
        wasSpectator = player.isSpectator();
        lastPlayer = player;
    }

    private static boolean isGlobalMode(HudConfig cfg) {
        return cfg != null && cfg.combatLog && cfg.globalDamageMode;
    }

    /**
     * Global PvP mode: ends the current life on health 0, the vanilla death
     * screen, entering spectator mode, a replaced player instance from a
     * respawn packet, a full-health respawn reset, or a far server teleport
     * after damage. This also covers servers that replace the death screen
     * with a spectator-like state before sending the player back to an arena.
     */
    private void checkGlobalDeath(Minecraft mc, EntityPlayerSP player, HudConfig cfg,
                                  float previousHealth, float previousAbsorption,
                                  float health, long now) {
        if (dead) {
            return;
        }
        boolean lifeHasDamage = CombatStats.totalDamage(totals) > 0.0F;
        if (!lifeHasDamage) {
            return;
        }
        boolean healthDeath = health <= 0.0F;
        boolean screenDeath = mc.currentScreen instanceof GuiGameOver;
        boolean spectatorNow = player.isSpectator();
        boolean spectatorDeath = spectatorNow && !wasSpectator;
        boolean playerReplaced = lastPlayer != null && lastPlayer != player;
        // Servers that cancel the death screen often restore health before teleporting,
        // or respawn at a nearby spawn point: a large jump straight to full health
        // after taking damage is a respawn even without a far teleport.
        boolean respawnHeal = isRespawnHeal(previousHealth, health, player.getMaxHealth());
        boolean teleportDeath = isTeleportRespawn(player, previousHealth, health, now);
        boolean strongDeath = healthDeath || screenDeath || spectatorDeath || playerReplaced;
        if (!strongDeath && (respawnHeal || teleportDeath) && hasRecentVictory(now)) {
            // Winning also restores full health / sends the player back; it is not a death.
            resetLifeWithoutDeath();
            return;
        }
        if (!strongDeath && respawnHeal) {
            // A low-health jump straight to full can be either death or a post-match
            // victory heal. Wait briefly for a victory chat before calling it death.
            pendingHealDeath = true;
            pendingHealTick = tick;
            pendingHealTime = now;
            pendingHealHealthBefore = previousHealth + previousAbsorption;
            return;
        }
        if (!strongDeath && !teleportDeath) {
            return;
        }
        // Some PvP servers cancel the death screen and immediately restore full
        // health in the same tick as the lethal blow, so the client never samples
        // the final health drop. Do not invent a final hit: report the last known
        // health as an explicit "xx -> end" marker instead.
        dead = true;
        deathTime = now;
        deathTick = tick;
        summaryPending = true;
        lastDeathSessionMs = now;
        captureDeath(mc, cfg, now, false, unconfirmedEndHealth(previousHealth + previousAbsorption));
    }

    private boolean hasRecentVictory(long now) {
        return lastVictoryChatMs > 0L && now >= lastVictoryChatMs
                && now - lastVictoryChatMs <= VICTORY_CHAT_WINDOW_MS;
    }

    /** Silent reset after a win: clears the life without printing a death summary. */
    private void resetLifeWithoutDeath() {
        pendingHealDeath = false;
        pendingHealTick = 0;
        pendingHealTime = 0L;
        pendingHealHealthBefore = 0.0F;
        lastVictoryChatMs = 0L;
        dead = false;
        beginNewLife();
    }

    private void confirmPendingHealDeath(Minecraft mc, HudConfig cfg) {
        int originTick = pendingHealTick;
        long originTime = pendingHealTime;
        float healthBefore = pendingHealHealthBefore;
        pendingHealDeath = false;
        pendingHealTick = 0;
        pendingHealTime = 0L;
        pendingHealHealthBefore = 0.0F;
        lastVictoryChatMs = 0L;
        dead = true;
        deathTime = originTime;
        deathTick = originTick;
        summaryPending = true;
        lastDeathSessionMs = originTime;
        captureDeath(mc, cfg, originTime, false, unconfirmedEndHealth(healthBefore));
    }

    /**
     * Remaining effective health to display as "xx -> end" when the lethal
     * damage never arrived as a sampled health drop. Returns -1 when the last
     * recorded hit already reached 0 (a real observed lethal drop) or when
     * there is nothing left to show.
     */
    private float unconfirmedEndHealth(float remaining) {
        if (remaining <= 0.05F) {
            return -1.0F;
        }
        CombatEvent last = recent.peekLast();
        if (last != null && last.healthAfter <= 0.01F) {
            return -1.0F;
        }
        return remaining;
    }

    private boolean isTeleportRespawn(EntityPlayerSP player, float previousHealth, float health, long now) {
        if (!hasLastPos) {
            return false;
        }
        double dx = player.posX - lastPosX;
        double dy = player.posY - lastPosY;
        double dz = player.posZ - lastPosZ;
        if (dx * dx + dy * dy + dz * dz < TELEPORT_DEATH_DISTANCE_SQ) {
            return false;
        }
        if (lastDamageMs <= 0L || now - lastDamageMs > MISSED_DEATH_DAMAGE_GRACE_MS) {
            return false;
        }
        float maxHealth = player.getMaxHealth();
        boolean restoredToFull = health >= maxHealth - 0.5F && previousHealth < maxHealth - 0.5F;
        boolean healedALot = health - previousHealth >= 4.0F;
        return restoredToFull || healedALot;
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

    /**
     * Detects a respawn health reset in global mode: health jumps straight back
     * to full from at most half health after recent damage. A single Instant
     * Health II heals at most 8 HP (plus at most one regeneration tick), so the
     * 9.5 HP / half-health floor keeps potion healing from ending a life early.
     */
    static boolean isRespawnHeal(float previousHealth, float health, float maxHealth) {
        if (maxHealth <= 0.0F) {
            return false;
        }
        float full = maxHealth - 0.5F;
        if (health < full || previousHealth >= full) {
            return false;
        }
        float gain = health - previousHealth;
        return previousHealth <= maxHealth * 0.5F
                && gain >= Math.min(9.5F, maxHealth * 0.5F);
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
        int combo = 0;
        if (event.attacker != null && event.isMelee()) {
            CombatStats.Totals total = totals.get(event.attacker);
            if (total != null) {
                combo = total.currentCombo;
            }
        }
        if (isFileEnabled()) {
            log().hit(event, combo);
        }
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg != null && cfg.combatLog && cfg.showHitHint) {
            HitHint.show(Minecraft.getMinecraft(), event, combo);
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
        if (player.isPotionActive(Potion.poison)) {
            return CombatEvent.Source.POISON;
        }
        if (player.isPotionActive(Potion.wither)) {
            return CombatEvent.Source.WITHER;
        }
        if (player.isInsideOfMaterial(Material.water) && player.getAir() <= -15) {
            return CombatEvent.Source.DROWN;
        }
        return CombatEvent.Source.UNKNOWN;
    }

    private static boolean projectileNear(Minecraft mc, EntityPlayerSP player, Class<? extends Entity> type) {
        AxisAlignedBB box = player.getEntityBoundingBox().expand(2.0D, 2.0D, 2.0D);
        List<Entity> entities = mc.theWorld.getEntitiesWithinAABB(type, box);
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
        captureDeath(mc, cfg, now, false, -1.0F);
    }

    private void captureDeath(Minecraft mc, HudConfig cfg, long now, boolean simulated) {
        captureDeath(mc, cfg, now, simulated, -1.0F);
    }

    private void captureDeath(Minecraft mc, HudConfig cfg, long now, boolean simulated, float endHealth) {
        boolean global = isGlobalMode(cfg);
        int seconds = cfg == null ? 10 : cfg.combatWindowSeconds;
        long since = global ? Long.MIN_VALUE : now - seconds * 1000L;
        List<CombatEvent> snapshot = new ArrayList<CombatEvent>();
        for (CombatEvent event : recent) {
            if (event.time <= now && (global || event.time >= since)) {
                snapshot.add(event);
            }
        }
        lastDeathEvents = snapshot;
        lastDeathTime = now;
        lastDeathWindowSeconds = global ? 0 : seconds;
        lastDeathHits = CombatStats.hitsInWindow(snapshot, since, now);
        lastDeathDamage = CombatStats.damageInWindow(snapshot, since, now);
        lastDeathTotals = copyTotals(totals);
        lastDeathSimulated = simulated;
        lastDeathGlobal = global;
        lastDeathEndHealth = endHealth;
        if (isFileEnabled()) {
            log().death(now, killerName(snapshot), lastDeathDamage, lastDeathHits,
                    global ? 0 : seconds, CombatStats.totalDamage(lastDeathTotals), global);
        }
        if (global) {
            // In global mode totals belong to one life. Keep the CSV open across
            // lives; it rotates on connection or mode changes.
            recent.clear();
            totals.clear();
            lastDamageMs = 0L;
            maxFallDistance = 0.0F;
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
                cfg == null ? HudConfig.SUMMARY_DETAILED : cfg.combatSummaryStyle,
                lastDeathGlobal, lastDeathEndHealth,
                cfg == null || cfg.summaryShowOverview,
                cfg == null || cfg.summaryShowHits,
                cfg == null || cfg.summaryShowTotals,
                cfg == null || cfg.summaryShowTypes);
    }

    /**
     * Sends the latest death summary to public chat. Compact mode sends one
     * clipped line immediately (with a 3 second cooldown); full mode sends the
     * first line immediately and queues the rest, one line per configured interval.
     */
    public int startPublicChatSend(boolean full) {
        return startPublicChatSend(full, null);
    }

    public int startPublicChatSend(boolean full, String prefixOverride) {
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || !cfg.combatLog) {
            return SEND_NOT_READY;
        }
        String prefix = HudConfig.normalizeSendPrefix(
                prefixOverride == null ? cfg.publicSendPrefix : prefixOverride);
        if (!publicChatQueue.isEmpty() || publicChatDonePending) {
            return SEND_BUSY;
        }
        List<CombatEvent> events = lastDeathEvents;
        if (events == null || events.isEmpty()) {
            return SEND_EMPTY;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.ingameGUI == null) {
            return SEND_NOT_READY;
        }
        long now = System.nanoTime();
        if (!full && hasPublicChatSend && now - lastPublicChatSendNanos < PUBLIC_SEND_COOLDOWN_NS) {
            return SEND_COOLDOWN;
        }
        publicChatDoneReady = false;
        Map<String, CombatStats.Totals> snapshotTotals =
                lastDeathTotals == null ? totals : lastDeathTotals;
        try {
            if (full) {
                List<String> lines = CombatReport.publicSummaryLines(mc, events, lastDeathTime,
                        lastDeathWindowSeconds, lastDeathHits, lastDeathDamage, snapshotTotals,
                        lastDeathGlobal, lastDeathEndHealth, lastDeathSimulated);
                if (lines.isEmpty()) {
                    return SEND_EMPTY;
                }
                mc.thePlayer.sendChatMessage(CombatReport.publicSendText(prefix, lines.get(0)));
                hasPublicChatSend = true;
                lastPublicChatSendNanos = System.nanoTime();
                lastPublicSendTotal = lines.size();
                if (lines.size() > 1) {
                    publicChatSendPrefix = prefix;
                    for (int i = 1; i < lines.size(); i++) {
                        publicChatQueue.addLast(lines.get(i));
                    }
                    publicChatTotalLines = lines.size();
                    publicChatDonePending = false;
                    nextPublicChatSendNanos = System.nanoTime() + publicSendIntervalNanos(cfg);
                    return SEND_FULL_STARTED;
                }
                return SEND_OK;
            }
            String line = CombatReport.publicCompactSummary(events, lastDeathTime,
                    lastDeathWindowSeconds, snapshotTotals, lastDeathGlobal, lastDeathSimulated);
            if (line == null || line.isEmpty()) {
                return SEND_EMPTY;
            }
            mc.thePlayer.sendChatMessage(CombatReport.publicSendText(prefix, line));
            hasPublicChatSend = true;
            lastPublicChatSendNanos = System.nanoTime();
            lastPublicSendTotal = 1;
            return SEND_OK;
        } catch (RuntimeException e) {
            publicChatQueue.clear();
            publicChatTotalLines = 0;
            publicChatDonePending = false;
            publicChatDoneReady = false;
            publicChatDoneLine = null;
            publicChatDoneLineNoPrefix = null;
            publicChatSendPrefix = "";
            return SEND_FAILED;
        }
    }

    private static long publicSendIntervalNanos(HudConfig cfg) {
        float seconds = cfg == null
                ? HudConfig.DEFAULT_SEND_FULL_INTERVAL_SECONDS
                : HudConfig.snapSendFullInterval(cfg.sendFullIntervalSeconds);
        return Math.round(seconds * 1000.0F) * 1000000L;
    }

    private void processPublicChatQueue(Minecraft mc) {
        if (publicChatDoneReady) {
            finishPublicChatSend(mc);
            return;
        }
        if (publicChatQueue.isEmpty()) {
            if (!publicChatDonePending) {
                return;
            }
            if (System.nanoTime() < nextPublicChatSendNanos) {
                return;
            }
            finishPublicChatSend(mc);
            return;
        }
        long now = System.nanoTime();
        if (now < nextPublicChatSendNanos) {
            return;
        }
        if (mc == null || mc.thePlayer == null || mc.ingameGUI == null) {
            return;
        }
        try {
            String line = publicChatQueue.removeFirst();
            HudConfig cfg = BedwarsInfoHud.config;
            String prefix = publicChatSendPrefix == null ? "" : publicChatSendPrefix;
            String sentText = CombatReport.publicSendText(prefix, line);
            mc.thePlayer.sendChatMessage(sentText);
            hasPublicChatSend = true;
            long sentAt = System.nanoTime();
            lastPublicChatSendNanos = sentAt;
            if (publicChatQueue.isEmpty()) {
                publicChatDonePending = true;
                publicChatDoneLine = sentText;
                publicChatDoneLineNoPrefix = !prefix.isEmpty() && sentText.startsWith(prefix)
                        ? sentText.substring(prefix.length()) : sentText;
                nextPublicChatSendNanos = sentAt + PUBLIC_SEND_DONE_FALLBACK_NS;
            } else {
                nextPublicChatSendNanos = sentAt + publicSendIntervalNanos(cfg);
            }
        } catch (RuntimeException e) {
            publicChatQueue.clear();
            publicChatTotalLines = 0;
            publicChatDonePending = false;
            publicChatDoneReady = false;
            publicChatDoneLine = null;
            publicChatDoneLineNoPrefix = null;
            publicChatSendPrefix = "";
            CombatReport.notifyLocal(mc, "bwinfohud.combat.send.failed");
        }
    }

    private void finishPublicChatSend(Minecraft mc) {
        if (!publicChatDonePending) {
            return;
        }
        publicChatDonePending = false;
        publicChatDoneReady = false;
        publicChatDoneLine = null;
        publicChatDoneLineNoPrefix = null;
        publicChatSendPrefix = "";
        int total = publicChatTotalLines;
        publicChatTotalLines = 0;
        if (mc != null && mc.thePlayer != null && mc.ingameGUI != null) {
            CombatReport.notifyLocal(mc, "bwinfohud.combat.send.full.done",
                    Integer.valueOf(total));
        }
    }

    public boolean cancelPublicChatSend() {
        if (publicChatQueue.isEmpty() && !publicChatDonePending) {
            return false;
        }
        publicChatQueue.clear();
        publicChatTotalLines = 0;
        publicChatDonePending = false;
        publicChatDoneReady = false;
        publicChatDoneLine = null;
        publicChatDoneLineNoPrefix = null;
        publicChatSendPrefix = "";
        return true;
    }

    public boolean isPublicChatBusy() {
        return !publicChatQueue.isEmpty() || publicChatDonePending;
    }

    public int lastPublicSendLineCount() {
        return lastPublicSendTotal;
    }

    private void ensureSession(Minecraft mc) {
        int key = System.identityHashCode(mc.theWorld) * 31 + mc.theWorld.provider.getDimensionId();
        if (hasWorld && key == worldKey) {
            return;
        }
        HudConfig cfg = BedwarsInfoHud.config;
        long now = System.currentTimeMillis();
        if (isGlobalMode(cfg)) {
            boolean firstWorld = !hasWorld;
            hasWorld = true;
            worldKey = key;
            if (pendingHealDeath) {
                if (hasRecentVictory(now)) {
                    resetLifeWithoutDeath();
                } else {
                    confirmPendingHealDeath(mc, cfg);
                }
                resetGlobalLifeState();
            } else if (!firstWorld && !dead && CombatStats.totalDamage(totals) > 0.0F) {
                // Global mode: changing world (arena -> lobby / next arena)
                // ends the current life even if the server skipped health 0,
                // unless the player just won the round.
                if (hasRecentVictory(now)) {
                    resetGlobalLifeState();
                } else {
                    dead = true;
                    deathTime = now;
                    deathTick = tick;
                    summaryPending = true;
                    lastDeathSessionMs = now;
                    captureDeath(mc, cfg, now, false, unconfirmedEndHealth(lastHealth + lastAbsorption));
                }
            } else {
                resetGlobalLifeState();
            }
            initialized = false;
            maxFallDistance = 0.0F;
            return;
        }
        hasWorld = true;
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
            captureDeath(mc, BedwarsInfoHud.config, now, false,
                    unconfirmedEndHealth(lastHealth + lastAbsorption));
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
        if (isGlobalMode(BedwarsInfoHud.config)) {
            totals.clear();
        }
        lastDamageMs = 0L;
        maxFallDistance = 0.0F;
        pendingHealDeath = false;
        pendingHealTick = 0;
        pendingHealTime = 0L;
        pendingHealHealthBefore = 0.0F;
        lastVictoryChatMs = 0L;
    }

    /**
     * Global-mode life reset that keeps the CSV writer and any pending death
     * summary / last-death snapshot alive across world changes.
     */
    private void resetGlobalLifeState() {
        totals.clear();
        recent.clear();
        initialized = false;
        dead = false;
        maxFallDistance = 0.0F;
        lastMotionX = 0.0D;
        lastMotionZ = 0.0D;
        lastPosX = 0.0D;
        lastPosY = 0.0D;
        lastPosZ = 0.0D;
        hasLastPos = false;
        wasSpectator = false;
        lastPlayer = null;
        lastHealth = 0.0F;
        lastAbsorption = 0.0F;
        lastDamageMs = 0L;
        lastVictoryChatMs = 0L;
        pendingHealDeath = false;
        pendingHealTick = 0;
        pendingHealTime = 0L;
        pendingHealHealthBefore = 0.0F;
        matchActive = false;
        matchEndRequested = false;
        matchEndPending = false;
        matchEndTick = 0;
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
        lastDeathGlobal = false;
        lastDeathEndHealth = -1.0F;
        carriedMatchTotals = null;
        carriedMatchDueTick = 0;
        publicChatQueue.clear();
        publicChatTotalLines = 0;
        publicChatDonePending = false;
        publicChatDoneReady = false;
        publicChatDoneLine = null;
        publicChatDoneLineNoPrefix = null;
        publicChatSendPrefix = "";
        lastPublicSendTotal = 0;
        nextPublicChatSendNanos = 0L;
        lastPublicChatSendNanos = 0L;
        hasPublicChatSend = false;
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
        lastPosX = 0.0D;
        lastPosY = 0.0D;
        lastPosZ = 0.0D;
        hasLastPos = false;
        wasSpectator = false;
        lastPlayer = null;
        lastDeathSessionMs = 0L;
        lastHealth = 0.0F;
        lastAbsorption = 0.0F;
        lastDamageMs = 0L;
        lastVictoryChatMs = 0L;
        pendingHealDeath = false;
        pendingHealTick = 0;
        pendingHealTime = 0L;
        pendingHealHealthBefore = 0.0F;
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
        captureDeath(mc, BedwarsInfoHud.config, now, true,
                unconfirmedEndHealth(debugHealth));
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
            log = new CombatLog(Minecraft.getMinecraft().mcDataDir);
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

    public boolean lastDeathGlobalMode() {
        return lastDeathGlobal;
    }

    public boolean lastDeathSimulated() {
        return lastDeathSimulated;
    }

    public float lastDeathEndHealth() {
        return lastDeathEndHealth;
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