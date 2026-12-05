package com.ximizuiro.bwinfohud;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the current gear and the tracked team upgrades into HUD entries.
 *
 * Bedwars upgrades protection for the whole team at once, so a single tier is
 * shown instead of one number per armor piece. When the server hides the
 * enchantments the chat / scoreboard tracker fills the gap.
 *
 * Entries keep the label and the level apart so the renderer can animate the
 * number independently (see HudAnimator).
 */
public final class HudText {

    private HudText() {
    }

    /** One label + level pair, e.g. "保护" and 2, or "P" and 2. */
    public static final class Entry {
        public final UpgradeParser.Type type;
        public final String label;
        public final int level;
        /** 0..1 row visibility; Mining / Forge animate this while appearing. */
        public final float reveal;

        Entry(UpgradeParser.Type type, String label, int level, float reveal) {
            this.type = type;
            this.label = label;
            this.level = level;
            this.reveal = reveal;
        }
    }

    public static List<Entry> collect(EntityPlayerSP player, HudConfig cfg) {
        List<Entry> entries = new ArrayList<Entry>();
        boolean debug = HudDebug.isActive();
        int protection;
        int sharpness;
        int mining;
        int forge;

        if (debug) {
            // The debug screen supplies all four rows itself. This also keeps
            // item enchantments and live tracker values out of the test preview.
            protection = HudDebug.level(UpgradeParser.Type.PROTECTION);
            sharpness = HudDebug.level(UpgradeParser.Type.SHARPNESS);
            mining = HudDebug.level(UpgradeParser.Type.MINING);
            forge = HudDebug.level(UpgradeParser.Type.FORGE);
        } else {
            if (player == null || player.inventory == null) {
                return entries;
            }

            int itemProtection = 0;
            ItemStack[] armor = player.inventory.armorInventory.toArray(new ItemStack[0]);
            for (int i = 0; i < 4 && i < armor.length; i++) {
                itemProtection = Math.max(itemProtection, EnchantScanner.protection(armor[i]));
            }
            int itemSharpness = EnchantScanner.sharpness(player.getHeldItemMainhand());

            // Cross check: the real enchantment on the gear is physical evidence.
            // If a purchase message was missed, these calls raise the tracked tier
            // so the HUD (and /bwih status) stay in sync with what you actually wear.
            if (cfg.trackUpgrades && cfg.syncFromItems) {
                UpgradeTracker.observe(UpgradeParser.Type.PROTECTION, itemProtection);
                UpgradeTracker.observe(UpgradeParser.Type.SHARPNESS, itemSharpness);
            }

            protection = Math.max(itemProtection, UpgradeTracker.get(UpgradeParser.Type.PROTECTION));
            sharpness = Math.max(itemSharpness, UpgradeTracker.get(UpgradeParser.Type.SHARPNESS));
            mining = UpgradeTracker.get(UpgradeParser.Type.MINING);
            forge = UpgradeTracker.get(UpgradeParser.Type.FORGE);
        }

        // Register every target before deciding visibility: mining / forge keep
        // rendering while a fade out is still in progress.
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, protection);
        HudAnimator.setTarget(UpgradeParser.Type.SHARPNESS, sharpness);
        HudAnimator.setTarget(UpgradeParser.Type.MINING, mining);
        HudAnimator.setTarget(UpgradeParser.Type.FORGE, forge);

        entries.add(new Entry(UpgradeParser.Type.PROTECTION, label(cfg, "bwinfohud.prot"), protection, 1.0F));
        entries.add(new Entry(UpgradeParser.Type.SHARPNESS, label(cfg, "bwinfohud.sharp"), sharpness, 1.0F));
        if ((debug || cfg.showMining) && (mining > 0 || HudAnimator.isAnimating(UpgradeParser.Type.MINING))) {
            entries.add(new Entry(UpgradeParser.Type.MINING, label(cfg, "bwinfohud.mining"),
                    mining, HudAnimator.reveal(UpgradeParser.Type.MINING)));
        }
        if ((debug || cfg.showForge) && (forge > 0 || HudAnimator.isAnimating(UpgradeParser.Type.FORGE))) {
            entries.add(new Entry(UpgradeParser.Type.FORGE, label(cfg, "bwinfohud.forge"),
                    forge, HudAnimator.reveal(UpgradeParser.Type.FORGE)));
        }
        return entries;
    }

    /**
     * Preview used by the settings screen when no player exists yet.
     */
    public static List<Entry> previewEntries(HudConfig cfg) {
        HudAnimator.setTarget(UpgradeParser.Type.PROTECTION, 2);
        HudAnimator.setTarget(UpgradeParser.Type.SHARPNESS, 1);
        List<Entry> entries = new ArrayList<Entry>();
        entries.add(new Entry(UpgradeParser.Type.PROTECTION, label(cfg, "bwinfohud.prot"), 2, 1.0F));
        entries.add(new Entry(UpgradeParser.Type.SHARPNESS, label(cfg, "bwinfohud.sharp"), 1, 1.0F));
        return entries;
    }

    /**
     * Non animated formatting, useful for debugging or callers that only need
     * plain strings. The HUD itself uses {@link #collect}.
     */
    public static List<String> build(EntityPlayerSP player, HudConfig cfg) {
        List<String> formatted = new ArrayList<String>();
        for (Entry entry : collect(player, cfg)) {
            formatted.add("\u00a77" + entry.label + ' ' + colorForLevel(entry.level) + entry.level);
        }
        return layout(formatted, cfg.layout == HudConfig.LAYOUT_VERTICAL);
    }

    static String label(HudConfig cfg, String key) {
        return I18n.format(key + labelSuffix(cfg.labelStyle));
    }

    /** Language suffix for the three label styles; kept pure for tests. */
    static String labelSuffix(int style) {
        switch (style) {
            case HudConfig.LABELS_SHORT:
                return ".short";
            case HudConfig.LABELS_ENGLISH:
                return ".english";
            default:
                return ".chinese";
        }
    }

    /**
     * @param entries  one rendered entry per upgrade, e.g. "§7保护 §f2"
     * @param vertical true = one entry per line, false = all entries in one row
     */
    static List<String> layout(List<String> entries, boolean vertical) {
        List<String> lines = new ArrayList<String>();
        if (entries == null || entries.isEmpty()) {
            return lines;
        }
        if (vertical) {
            lines.addAll(entries);
            return lines;
        }
        StringBuilder line = new StringBuilder();
        for (String entry : entries) {
            if (line.length() > 0) {
                line.append("   ");
            }
            line.append(entry);
        }
        lines.add(line.toString());
        return lines;
    }

    public static String colorForLevel(int level) {
        switch (level) {
            case 0:
                return "\u00a78";
            case 1:
                return "\u00a7f";
            case 2:
                return "\u00a76";
            case 3:
                return "\u00a7b";
            case 4:
                return "\u00a7c";
            default:
                return "\u00a7d";
        }
    }

    /** Same palette as {@link #colorForLevel}, as a plain RGB value. */
    public static int rgbForLevel(int level) {
        switch (level) {
            case 0:
                return 0x555555;
            case 1:
                return 0xFFFFFF;
            case 2:
                return 0xFFAA00;
            case 3:
                return 0x55FFFF;
            case 4:
                return 0xFF5555;
            default:
                return 0xFF55FF;
        }
    }
}
