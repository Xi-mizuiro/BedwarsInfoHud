package com.ximizuiro.bwinfohud;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the current gear and the tracked team upgrades into the HUD lines.
 *
 * Bedwars upgrades protection for the whole team at once, so a single tier is
 * shown instead of one number per armor piece. When the server hides the
 * enchantments the chat / scoreboard tracker fills the gap.
 *
 * Layout: horizontal (one row) or vertical (one entry per line), see HudConfig.layout.
 */
public final class HudText {

    private HudText() {
    }

    public static List<String> build(EntityPlayerSP player, HudConfig cfg) {
        List<String> lines = new ArrayList<String>();
        if (player == null || player.inventory == null) {
            return lines;
        }

        int itemProtection = 0;
        ItemStack[] armor = player.inventory.armorInventory;
        for (int i = 0; i < 4 && i < armor.length; i++) {
            itemProtection = Math.max(itemProtection, EnchantScanner.protection(armor[i]));
        }
        int itemSharpness = EnchantScanner.sharpness(player.getHeldItem());

        // Cross check: the real enchantment on the gear is physical evidence.
        // If a purchase message was missed, these calls raise the tracked tier
        // so the HUD (and /bwih status) stay in sync with what you actually wear.
        if (cfg.trackUpgrades && cfg.syncFromItems) {
            UpgradeTracker.observe(UpgradeParser.Type.PROTECTION, itemProtection);
            UpgradeTracker.observe(UpgradeParser.Type.SHARPNESS, itemSharpness);
        }

        int protection = Math.max(itemProtection, UpgradeTracker.get(UpgradeParser.Type.PROTECTION));
        int sharpness = Math.max(itemSharpness, UpgradeTracker.get(UpgradeParser.Type.SHARPNESS));
        int mining = UpgradeTracker.get(UpgradeParser.Type.MINING);
        int forge = UpgradeTracker.get(UpgradeParser.Type.FORGE);

        List<String> entries = new ArrayList<String>();
        entries.add(entry(cfg, "bwinfohud.prot", protection));
        entries.add(entry(cfg, "bwinfohud.sharp", sharpness));
        if (cfg.showMining && mining > 0) {
            entries.add(entry(cfg, "bwinfohud.mining", mining));
        }
        if (cfg.showForge && forge > 0) {
            entries.add(entry(cfg, "bwinfohud.forge", forge));
        }
        return layout(entries, cfg.layout == HudConfig.LAYOUT_VERTICAL);
    }

    private static String entry(HudConfig cfg, String key, int level) {
        // Short mode reads "P 2", full mode reads "保护 2".
        String label = StatCollector.translateToLocal(cfg.shortLabels ? key + ".short" : key);
        return "\u00a77" + label + ' ' + colorForLevel(level) + level;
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
}
