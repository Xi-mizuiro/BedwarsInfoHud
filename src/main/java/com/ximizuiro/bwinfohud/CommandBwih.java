package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Client side helper command:
 * /bwih                       show the tracked tiers
 * /bwih set prot|sharp|mining|forge <0-20>
 * /bwih reset
 * /bwih track on|off
 * /bwih dump                  export the recent system chat lines
 */
public class CommandBwih extends CommandBase {

    @Override
    public String getCommandName() {
        return "bwih";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/bwih [status|set <prot|sharp|mining|forge> <level>|reset|track <on|off>|alias [list|add|remove|clear]|dump|log [clear|<page>]|copy|send [full] [prefix]|send cancel|combat <on|off>|debug ...]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) throws CommandException {
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null) {
            reply(sender, EnumChatFormatting.RED + "HUD config is not ready yet.");
            return;
        }
        if (args.length == 0 || "status".equalsIgnoreCase(args[0])) {
            reply(sender, EnumChatFormatting.GRAY + "BedwarsInfoHud " + BedwarsInfoHud.VERSION
                    + "  tracking=" + (cfg.trackUpgrades ? "on" : "off"));
            String lastChat = UpgradeTracker.lastChatLine();
            reply(sender, EnumChatFormatting.DARK_GRAY + "Chat seen: " + UpgradeTracker.chatLinesSeen()
                    + (lastChat.isEmpty() ? "" : "  last: " + shorten(lastChat)));
            reply(sender, EnumChatFormatting.GRAY + "Protection " + EnumChatFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.PROTECTION)
                    + EnumChatFormatting.GRAY + "  Sharpness " + EnumChatFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.SHARPNESS)
                    + EnumChatFormatting.GRAY + "  Mining " + EnumChatFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.MINING)
                    + EnumChatFormatting.GRAY + "  Forge " + EnumChatFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.FORGE));
            DamageTracker tracker = DamageTracker.get();
            String logPath = tracker == null ? "" : tracker.logPath();
            reply(sender, tr(cfg.combatLog ? "bwinfohud.combat.status.on" : "bwinfohud.combat.status.off")
                    + (logPath.isEmpty() ? "" : EnumChatFormatting.DARK_GRAY + "  " + logPath));
            reply(sender, EnumChatFormatting.DARK_GRAY + "Override: /bwih set prot 2, /bwih reset");
            return;
        }
        if ("reset".equalsIgnoreCase(args[0])) {
            UpgradeTracker.reset();
            reply(sender, EnumChatFormatting.GREEN + "Team upgrade tiers reset.");
            return;
        }
        if ("track".equalsIgnoreCase(args[0])) {
            boolean on = args.length < 2 || !"off".equalsIgnoreCase(args[1]);
            cfg.trackUpgrades = on;
            cfg.save();
            if (!on) {
                UpgradeTracker.reset();
            }
            reply(sender, EnumChatFormatting.GREEN + "Upgrade tracking " + (on ? "enabled" : "disabled") + ".");
            return;
        }
        if ("alias".equalsIgnoreCase(args[0])) {
            handleAlias(sender, args);
            return;
        }
        if ("log".equalsIgnoreCase(args[0])) {
            DamageTracker tracker = DamageTracker.get();
            if (tracker == null) {
                reply(sender, EnumChatFormatting.RED + "Combat tracker is not ready yet.");
                return;
            }
            if (args.length >= 2 && "clear".equalsIgnoreCase(args[1])) {
                tracker.clearAll();
                reply(sender, tr("bwinfohud.combat.log.cleared"));
                return;
            }
            int page = 1;
            if (args.length >= 2) {
                try {
                    page = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    reply(sender, EnumChatFormatting.RED + "/bwih log [clear|<page>]");
                    return;
                }
            }
            List<CombatEvent> events = tracker.lastDeathEvents();
            if (events == null || events.isEmpty()) {
                CombatReport.sessionSummary(sender, tracker.totals(),
                        cfg.combatLog && cfg.globalDamageMode);
                return;
            }
            Map<String, CombatStats.Totals> totals = tracker.lastDeathTotals();
            CombatReport.timeline(sender, events, tracker.lastDeathTime(), tracker.lastDeathWindowSeconds(),
                    tracker.lastDeathHits(), tracker.lastDeathDamage(),
                    totals == null ? tracker.totals() : totals, tracker.lastDeathGlobalMode(),
                    tracker.lastDeathEndHealth(), page);
            return;
        }
        if ("copy".equalsIgnoreCase(args[0])) {
            DamageTracker tracker = DamageTracker.get();
            if (tracker == null) {
                reply(sender, EnumChatFormatting.RED + "Combat tracker is not ready yet.");
                return;
            }
            List<CombatEvent> events = tracker.lastDeathEvents();
            if (events == null || events.isEmpty()) {
                reply(sender, tr("bwinfohud.combat.copy.empty"));
                return;
            }
            Map<String, CombatStats.Totals> totals = tracker.lastDeathTotals();
            String text = CombatReport.copyText(events, tracker.lastDeathTime(),
                    tracker.lastDeathWindowSeconds(), tracker.lastDeathHits(),
                    tracker.lastDeathDamage(), totals == null ? tracker.totals() : totals,
                    tracker.lastDeathGlobalMode(), tracker.lastDeathEndHealth(),
                    tracker.lastDeathSimulated());
            if (copyToClipboard(text)) {
                reply(sender, tr("bwinfohud.combat.copy.done", Integer.valueOf(events.size())));
            } else {
                reply(sender, tr("bwinfohud.combat.copy.failed"));
            }
            return;
        }
        if ("send".equalsIgnoreCase(args[0])) {
            DamageTracker tracker = DamageTracker.get();
            if (tracker == null) {
                reply(sender, tr("bwinfohud.combat.send.notready"));
                return;
            }
            if (args.length >= 2 && "cancel".equalsIgnoreCase(args[1])) {
                if (args.length > 2) {
                    reply(sender, EnumChatFormatting.RED + "/bwih send [full] [prefix] | /bwih send cancel");
                    return;
                }
                reply(sender, tr(tracker.cancelPublicChatSend()
                        ? "bwinfohud.combat.send.cancelled" : "bwinfohud.combat.send.none"));
                return;
            }
            boolean full = args.length >= 2 && "full".equalsIgnoreCase(args[1]);
            String prefixOverride = null;
            if (full) {
                if (args.length >= 3) {
                    prefixOverride = joinArgs(args, 2);
                }
            } else if (args.length >= 2) {
                prefixOverride = joinArgs(args, 1);
            }
            int result = tracker.startPublicChatSend(full, prefixOverride);
            if (result == DamageTracker.SEND_FULL_STARTED) {
                HudConfig config = BedwarsInfoHud.config;
                float interval = config == null
                        ? HudConfig.DEFAULT_SEND_FULL_INTERVAL_SECONDS
                        : config.sendFullIntervalSeconds;
                reply(sender, tr("bwinfohud.combat.send.full.started",
                        Integer.valueOf(tracker.lastPublicSendLineCount()),
                        String.format(Locale.ROOT, "%.1f", interval)));
                return;
            }
            reply(sender, tr(sendResultKey(result)));
            return;
        }
        if ("combat".equalsIgnoreCase(args[0])) {
            boolean on = args.length < 2 || !"off".equalsIgnoreCase(args[1]);
            cfg.combatLog = on;
            if (!on) {
                cfg.globalDamageMode = false;
            }
            cfg.save();
            DamageTracker.syncRegistration();
            reply(sender, tr(on ? "bwinfohud.combat.toggle.on" : "bwinfohud.combat.toggle.off"));
            return;
        }
        if ("debug".equalsIgnoreCase(args[0])) {
            handleDebug(sender, args);
            return;
        }
        if ("dump".equalsIgnoreCase(args[0])) {
            File file = new File(Minecraft.getMinecraft().mcDataDir, "config/bwinfohud-chat.log");
            try {
                UpgradeTracker.dumpRecent(file);
                reply(sender, EnumChatFormatting.GREEN + "Saved: " + file.getAbsolutePath());
            } catch (IOException e) {
                reply(sender, EnumChatFormatting.RED + "Could not write " + file.getAbsolutePath()
                        + " (" + e.getMessage() + ")");
            }
            return;
        }
        if ("set".equalsIgnoreCase(args[0]) && args.length >= 3) {
            UpgradeParser.Type type = parseType(args[1]);
            if (type == null) {
                reply(sender, EnumChatFormatting.RED + "Unknown type: " + args[1]
                        + " (prot|sharp|mining|forge)");
                return;
            }
            int level;
            try {
                level = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                reply(sender, EnumChatFormatting.RED + "Level must be a number, 0-20.");
                return;
            }
            level = Math.max(0, Math.min(20, level));
            UpgradeTracker.forceSet(type, level);
            reply(sender, EnumChatFormatting.GREEN + args[1] + " forced to " + level
                    + " for this session.");
            return;
        }
        reply(sender, EnumChatFormatting.RED + getCommandUsage(sender));
    }

    private static void handleDebug(ICommandSender sender, String[] args) {
        DamageTracker tracker = DamageTracker.get();
        if (tracker == null) {
            reply(sender, tr("bwinfohud.gui.combatdebug.status.notready"));
            return;
        }
        String usage = "/bwih debug <hit <伤害> [攻击者] [来源]|combo [攻击者] [刀数]|mixed|match|death|clear>";
        if (args.length < 2) {
            reply(sender, EnumChatFormatting.RED + usage);
            return;
        }
        String action = args[1];
        if ("clear".equalsIgnoreCase(action)) {
            tracker.debugClear();
            reply(sender, tr("bwinfohud.gui.combatdebug.status.clear"));
            return;
        }
        if ("death".equalsIgnoreCase(action)) {
            boolean printed = tracker.debugDeath(Minecraft.getMinecraft());
            reply(sender, tr(printed ? "bwinfohud.gui.combatdebug.status.death"
                    : "bwinfohud.gui.combatdebug.status.empty"));
            return;
        }
        if ("match".equalsIgnoreCase(action)) {
            CombatDebug.match(tracker, Minecraft.getMinecraft());
            reply(sender, tr("bwinfohud.gui.combatdebug.status.match"));
            return;
        }
        if ("mixed".equalsIgnoreCase(action)) {
            CombatDebug.mixed(tracker);
            reply(sender, tr("bwinfohud.gui.combatdebug.status.mixed"));
            return;
        }
        if ("combo".equalsIgnoreCase(action)) {
            String attacker = args.length >= 3 ? args[2] : "Steve";
            int hits = 3;
            if (args.length >= 4) {
                try {
                    hits = Integer.parseInt(args[3]);
                } catch (NumberFormatException e) {
                    reply(sender, EnumChatFormatting.RED + "Hits must be a number, 2-10.");
                    return;
                }
            }
            hits = Math.max(2, Math.min(10, hits));
            CombatDebug.combo(tracker, attacker, hits, 4.5F);
            reply(sender, tr("bwinfohud.gui.combatdebug.status.combo"));
            return;
        }
        if ("hit".equalsIgnoreCase(action)) {
            if (args.length < 3) {
                reply(sender, EnumChatFormatting.RED + usage);
                return;
            }
            float damage;
            try {
                damage = Float.parseFloat(args[2]);
            } catch (NumberFormatException e) {
                reply(sender, EnumChatFormatting.RED + "Damage must be a number.");
                return;
            }
            damage = Math.max(0.1F, Math.min(20.0F, damage));
            CombatEvent.Source source = CombatEvent.Source.MELEE;
            if (args.length >= 5) {
                source = CombatDebug.parseSource(args[4]);
                if (source == null) {
                    reply(sender, EnumChatFormatting.RED + "Unknown source: " + args[4]
                            + " (melee|arrow|fireball|snowball|fall|fire|lava|poison|wither|void|explosion|drown|unknown)");
                    return;
                }
            }
            String attacker = args.length >= 4 ? args[3] : null;
            CombatDebug.hit(tracker, attacker, damage, source);
            reply(sender, tr("bwinfohud.gui.combatdebug.status.hit"));
            return;
        }
        reply(sender, EnumChatFormatting.RED + usage);
    }

    private static void handleAlias(ICommandSender sender, String[] args) {
        String usage = "Usage: /bwih alias [list|add <prot|sharp|mining|forge> <alias> [level]|remove <prot|sharp|mining|forge> <alias>|clear]";
        if (args.length < 2 || "list".equalsIgnoreCase(args[1])) {
            List<UpgradeAliases.Entry> all = UpgradeAliases.all();
            if (all.isEmpty()) {
                reply(sender, EnumChatFormatting.GRAY + "No custom aliases. Add them in the settings screen or with /bwih alias add.");
                return;
            }
            reply(sender, EnumChatFormatting.GRAY + "Custom aliases (" + all.size() + "):");
            for (UpgradeParser.Type type : UpgradeParser.Type.values()) {
                StringBuilder line = new StringBuilder();
                for (UpgradeAliases.Entry entry : all) {
                    if (entry.type != type) {
                        continue;
                    }
                    if (line.length() > 0) {
                        line.append(EnumChatFormatting.GRAY).append(", ");
                    }
                    line.append(EnumChatFormatting.WHITE).append(entry.text)
                            .append(EnumChatFormatting.DARK_GRAY).append(" (")
                            .append(EnumChatFormatting.GRAY)
                            .append(entry.level > 0 ? Integer.toString(entry.level) : "auto")
                            .append(EnumChatFormatting.DARK_GRAY).append(")");
                }
                if (line.length() > 0) {
                    reply(sender, EnumChatFormatting.AQUA + typeLabel(type) + EnumChatFormatting.GRAY + ": " + line);
                }
            }
            return;
        }
        if ("add".equalsIgnoreCase(args[1])) {
            if (args.length < 4) {
                reply(sender, EnumChatFormatting.RED + usage);
                return;
            }
            UpgradeParser.Type type = parseType(args[2]);
            if (type == null) {
                reply(sender, EnumChatFormatting.RED + "Unknown type: " + args[2]
                        + " (prot|sharp|mining|forge)");
                return;
            }
            int level = UpgradeAliases.LEVEL_AUTO;
            int aliasEnd = args.length;
            if (args.length >= 5) {
                String last = args[args.length - 1];
                try {
                    level = Integer.parseInt(last);
                    aliasEnd = args.length - 1;
                    if (level < UpgradeAliases.MIN_LEVEL || level > UpgradeAliases.MAX_LEVEL) {
                        reply(sender, EnumChatFormatting.RED
                                + aliasError(UpgradeAliases.AddResult.INVALID_LEVEL));
                        return;
                    }
                } catch (NumberFormatException ignored) {
                    // The trailing token is part of the alias text.
                }
                if (aliasEnd <= 3) {
                    reply(sender, EnumChatFormatting.RED + usage);
                    return;
                }
            }
            StringBuilder alias = new StringBuilder();
            for (int i = 3; i < aliasEnd; i++) {
                if (alias.length() > 0) {
                    alias.append(' ');
                }
                alias.append(args[i]);
            }
            UpgradeAliases.AddResult result = UpgradeAliases.add(type, alias.toString(), level);
            if (result == UpgradeAliases.AddResult.ADDED || result == UpgradeAliases.AddResult.UPDATED) {
                reply(sender, EnumChatFormatting.GREEN + (result == UpgradeAliases.AddResult.ADDED ? "Added" : "Updated")
                        + " alias: " + UpgradeAliases.typeId(type) + " = " + UpgradeAliases.normalizeAliasText(alias.toString())
                        + (level > 0 ? " (level " + level + ")" : " (auto)"));
            } else {
                reply(sender, EnumChatFormatting.RED + aliasError(result));
            }
            return;
        }
        if ("remove".equalsIgnoreCase(args[1])) {
            if (args.length < 4) {
                reply(sender, EnumChatFormatting.RED + usage);
                return;
            }
            UpgradeParser.Type type = parseType(args[2]);
            if (type == null) {
                reply(sender, EnumChatFormatting.RED + "Unknown type: " + args[2]
                        + " (prot|sharp|mining|forge)");
                return;
            }
            StringBuilder alias = new StringBuilder();
            for (int i = 3; i < args.length; i++) {
                if (alias.length() > 0) {
                    alias.append(' ');
                }
                alias.append(args[i]);
            }
            UpgradeAliases.RemoveResult result = UpgradeAliases.remove(type, alias.toString());
            if (result == UpgradeAliases.RemoveResult.REMOVED) {
                reply(sender, EnumChatFormatting.GREEN + "Removed alias: " + UpgradeAliases.typeId(type)
                        + " = " + UpgradeAliases.normalizeAliasText(alias.toString()));
            } else if (result == UpgradeAliases.RemoveResult.NOT_FOUND) {
                reply(sender, EnumChatFormatting.RED + "Alias not found.");
            } else {
                reply(sender, EnumChatFormatting.RED + "Could not save " + aliasesPath());
            }
            return;
        }
        if ("clear".equalsIgnoreCase(args[1])) {
            int removed = UpgradeAliases.clearAll();
            if (removed < 0) {
                reply(sender, EnumChatFormatting.RED + "Could not save " + aliasesPath());
            } else {
                reply(sender, EnumChatFormatting.GREEN + "Cleared " + removed + " custom aliases.");
            }
            return;
        }
        reply(sender, EnumChatFormatting.RED + usage);
    }

    private static String aliasError(UpgradeAliases.AddResult result) {
        switch (result) {
            case EMPTY:
                return "Alias cannot be empty.";
            case TOO_SHORT:
                return "Alias must be at least " + UpgradeAliases.MIN_LENGTH + " characters.";
            case TOO_LONG:
                return "Alias can be at most " + UpgradeAliases.MAX_LENGTH + " characters.";
            case INVALID_CHAR:
                return "Alias cannot contain =, | or control characters.";
            case INVALID_LEVEL:
                return "Level must be 1-20 (or omit for auto).";
            case LIMIT:
                return "Alias limit reached (" + UpgradeAliases.MAX_ENTRIES + ").";
            case SAVE_FAILED:
            default:
                return "Could not save " + aliasesPath();
        }
    }

    private static String aliasesPath() {
        File file = UpgradeAliases.file();
        return file == null ? "config/bwinfohud/aliases.txt" : file.getAbsolutePath();
    }

    private static String typeLabel(UpgradeParser.Type type) {
        switch (type) {
            case PROTECTION:
                return tr("bwinfohud.prot");
            case SHARPNESS:
                return tr("bwinfohud.sharp");
            case MINING:
                return tr("bwinfohud.mining");
            case FORGE:
            default:
                return tr("bwinfohud.forge");
        }
    }

    private static String sendResultKey(int result) {
        switch (result) {
            case DamageTracker.SEND_OK:
                return "bwinfohud.combat.send.done";
            case DamageTracker.SEND_EMPTY:
                return "bwinfohud.combat.send.empty";
            case DamageTracker.SEND_BUSY:
                return "bwinfohud.combat.send.busy";
            case DamageTracker.SEND_COOLDOWN:
                return "bwinfohud.combat.send.cooldown";
            case DamageTracker.SEND_FAILED:
                return "bwinfohud.combat.send.failed";
            case DamageTracker.SEND_NOT_READY:
            default:
                return "bwinfohud.combat.send.notready";
        }
    }

    private static UpgradeParser.Type parseType(String arg) {
        if ("prot".equalsIgnoreCase(arg) || "protection".equalsIgnoreCase(arg)) {
            return UpgradeParser.Type.PROTECTION;
        }
        if ("sharp".equalsIgnoreCase(arg) || "sharpness".equalsIgnoreCase(arg)) {
            return UpgradeParser.Type.SHARPNESS;
        }
        if ("mining".equalsIgnoreCase(arg) || "haste".equalsIgnoreCase(arg)) {
            return UpgradeParser.Type.MINING;
        }
        if ("forge".equalsIgnoreCase(arg)) {
            return UpgradeParser.Type.FORGE;
        }
        return null;
    }

    private static String joinArgs(String[] args, int start) {
        StringBuilder joined = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (joined.length() > 0) {
                joined.append(' ');
            }
            joined.append(args[i]);
        }
        return joined.toString();
    }

    private static String shorten(String text) {
        return text.length() <= 48 ? text : text.substring(0, 48) + "...";
    }

    private static String tr(String key, Object... args) {
        String pattern = StatCollector.translateToLocal(key);
        if (args.length == 0) {
            return pattern;
        }
        try {
            return String.format(Locale.ROOT, pattern, args);
        } catch (RuntimeException e) {
            return pattern;
        }
    }

    private static boolean copyToClipboard(String text) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(text), null);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void reply(ICommandSender sender, String message) {
        sender.addChatMessage(new ChatComponentText(message));
    }
}
