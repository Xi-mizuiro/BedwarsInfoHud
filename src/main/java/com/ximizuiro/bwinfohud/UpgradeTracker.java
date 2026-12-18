package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedList;

/**
 * Tracks the team upgrade tiers of the current game by listening to system chat
 * and the sidebar scoreboard. Everything is best effort: when a server hides the
 * information the HUD simply falls back to the enchantments on your own items.
 */
public class UpgradeTracker {

    private static final int[] LEVELS = new int[UpgradeParser.Type.values().length];
    private static final Object LOCK = new Object();
    private static final LinkedList<String> RECENT = new LinkedList<String>();
    private static final int MAX_RECENT = 100;

    /** True while the client is inside a world. Respawn swaps WorldClient instances, so identity cannot be used. */
    private static boolean inWorld;
    private static int lastDimension = Integer.MIN_VALUE;
    private static int tickCounter;

    // Diagnostics for /bwih status: proves whether chat reaches the tracker at all.
    private static volatile int chatLines;
    private static volatile String lastChat = "";

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || event == null || event.message == null) {
            return;
        }
        String plain = UpgradeParser.stripColor(event.message.getUnformattedText()).trim();
        if (plain.isEmpty() || UpgradeParser.isPlayerChat(plain)) {
            return;
        }
        // Always keep a small ring buffer: /bwih dump must work even while tracking is off.
        remember(plain);
        if (!cfg.trackUpgrades) {
            return;
        }
        // A purchase line may contain words like "失败" ("purchase failed"); never
        // treat those as the end of the round.
        if (!UpgradeParser.isUpgradeMessage(plain) && UpgradeParser.isRoundEnd(plain)) {
            reset();
            return;
        }
        apply(plain, true);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            return;
        }
        if (mc.theWorld == null) {
            inWorld = false;
            return;
        }
        // 1.8.9 builds a new WorldClient on every respawn, so comparing object
        // identity wiped the tracked tiers each time the player died. Only a
        // dimension change or a real re-join resets now.
        int dimension = mc.theWorld.provider.getDimensionId();
        if (!inWorld) {
            inWorld = true;
            lastDimension = dimension;
            reset();
            return;
        }
        if (dimension != lastDimension) {
            lastDimension = dimension;
            reset();
            return;
        }

        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null || !cfg.trackUpgrades || mc.thePlayer == null) {
            return;
        }
        if (++tickCounter % 20 == 0) {
            scanScoreboard(mc);
        }
    }

    private void scanScoreboard(Minecraft mc) {
        try {
            Scoreboard scoreboard = mc.theWorld.getScoreboard();
            if (scoreboard == null) {
                return;
            }
            net.minecraft.scoreboard.ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(1);
            if (objective == null) {
                return;
            }
            Collection<Score> scores = scoreboard.getSortedScores(objective);
            if (scores == null) {
                return;
            }
            for (Score score : scores) {
                if (score == null || score.getPlayerName() == null) {
                    continue;
                }
                String playerName = score.getPlayerName();
                Team team = scoreboard.getPlayersTeam(playerName);
                String line = ScorePlayerTeam.formatPlayerName(team, playerName);
                apply(UpgradeParser.stripColor(line).trim(), false);
            }
        } catch (Throwable ignored) {
            // A modded scoreboard should never crash the HUD.
        }
    }

    void apply(String text, boolean fromChat) {
        if (text == null || text.isEmpty() || UpgradeParser.isUpgradeFailure(text)) {
            return;
        }
        boolean upgradeMessage = UpgradeParser.isUpgradeMessage(text);
        for (UpgradeParser.Type type : UpgradeParser.Type.values()) {
            int level = UpgradeParser.parseLevel(text, type);
            // A sidebar / chat line can list the pickaxe's Efficiency or a Haste
            // buff. Mining only trusts explicit shop aliases on the scoreboard,
            // and purchase / team-upgrade wording in chat.
            boolean miningAllowed = type != UpgradeParser.Type.MINING
                    || (fromChat
                    ? UpgradeParser.isMiningUpgradeText(text)
                    : UpgradeParser.parseAliasLevel(text, type) > 0);
            if (level > 0) {
                if (miningAllowed && (!fromChat || upgradeMessage)) {
                    raise(type, level);
                }
            } else if (fromChat && upgradeMessage && miningAllowed && UpgradeParser.containsKeyword(text, type)) {
                // "Your team unlocked Sharpened Swords" without a number means one more tier.
                raise(type, raw(type) + 1);
            }
        }
    }

    private static void raise(UpgradeParser.Type type, int level) {
        synchronized (LOCK) {
            int index = type.ordinal();
            if (level > LEVELS[index]) {
                LEVELS[index] = level;
            }
        }
    }

    /**
     * Physical evidence from the worn gear: a level read from NBT / lore can
     * correct the tracked tier when a chat message was missed or filtered out.
     */
    public static void observe(UpgradeParser.Type type, int level) {
        if (level > 0) {
            raise(type, level);
        }
    }

    public static int raw(UpgradeParser.Type type) {
        synchronized (LOCK) {
            return LEVELS[type.ordinal()];
        }
    }

    /**
     * Level used by the HUD: a manual override always wins, otherwise the tracked tier.
     */
    public static int get(UpgradeParser.Type type) {
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg != null) {
            int override = cfg.overrideFor(type);
            if (override >= 0) {
                return override;
            }
        }
        synchronized (LOCK) {
            return LEVELS[type.ordinal()];
        }
    }

    public static void forceSet(UpgradeParser.Type type, int level) {
        synchronized (LOCK) {
            LEVELS[type.ordinal()] = Math.max(0, level);
        }
    }

    public static void reset() {
        synchronized (LOCK) {
            for (int i = 0; i < LEVELS.length; i++) {
                LEVELS[i] = 0;
            }
        }
    }

    /** Total system chat lines seen since the client started (diagnostics). */
    public static int chatLinesSeen() {
        return chatLines;
    }

    public static String lastChatLine() {
        return lastChat;
    }

    public static void remember(String line) {
        chatLines++;
        lastChat = line;
        synchronized (RECENT) {
            RECENT.addLast(line);
            while (RECENT.size() > MAX_RECENT) {
                RECENT.removeFirst();
            }
        }
    }

    public static void dumpRecent(File file) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        // UTF-8 so Chinese chat lines stay readable in any editor.
        Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8);
        try {
            synchronized (RECENT) {
                for (String line : RECENT) {
                    writer.write(line);
                    writer.write("\r\n");
                }
            }
        } finally {
            writer.close();
        }
    }
}
