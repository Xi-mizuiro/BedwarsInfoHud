package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

import java.io.File;
import java.io.IOException;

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
    public String getName() {
        return "bwih";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/bwih [status|set <prot|sharp|mining|forge> <level>|reset|track <on|off>|dump]";
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        HudConfig cfg = BedwarsInfoHud.config;
        if (cfg == null) {
            reply(sender, TextFormatting.RED + "HUD config is not ready yet.");
            return;
        }
        if (args.length == 0 || "status".equalsIgnoreCase(args[0])) {
            reply(sender, TextFormatting.GRAY + "BedwarsInfoHud " + BedwarsInfoHud.VERSION
                    + "  tracking=" + (cfg.trackUpgrades ? "on" : "off"));
            String lastChat = UpgradeTracker.lastChatLine();
            reply(sender, TextFormatting.DARK_GRAY + "Chat seen: " + UpgradeTracker.chatLinesSeen()
                    + (lastChat.isEmpty() ? "" : "  last: " + shorten(lastChat)));
            reply(sender, TextFormatting.GRAY + "Protection " + TextFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.PROTECTION)
                    + TextFormatting.GRAY + "  Sharpness " + TextFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.SHARPNESS)
                    + TextFormatting.GRAY + "  Mining " + TextFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.MINING)
                    + TextFormatting.GRAY + "  Forge " + TextFormatting.WHITE
                    + UpgradeTracker.get(UpgradeParser.Type.FORGE));
            reply(sender, TextFormatting.DARK_GRAY + "Override: /bwih set prot 2, /bwih reset");
            return;
        }
        if ("reset".equalsIgnoreCase(args[0])) {
            UpgradeTracker.reset();
            reply(sender, TextFormatting.GREEN + "Team upgrade tiers reset.");
            return;
        }
        if ("track".equalsIgnoreCase(args[0])) {
            boolean on = args.length < 2 || !"off".equalsIgnoreCase(args[1]);
            cfg.trackUpgrades = on;
            cfg.save();
            if (!on) {
                UpgradeTracker.reset();
            }
            reply(sender, TextFormatting.GREEN + "Upgrade tracking " + (on ? "enabled" : "disabled") + ".");
            return;
        }
        if ("dump".equalsIgnoreCase(args[0])) {
            File file = new File(Minecraft.getMinecraft().gameDir, "config/bwinfohud-chat.log");
            try {
                UpgradeTracker.dumpRecent(file);
                reply(sender, TextFormatting.GREEN + "Saved: " + file.getAbsolutePath());
            } catch (IOException e) {
                reply(sender, TextFormatting.RED + "Could not write " + file.getAbsolutePath()
                        + " (" + e.getMessage() + ")");
            }
            return;
        }
        if ("set".equalsIgnoreCase(args[0]) && args.length >= 3) {
            UpgradeParser.Type type = parseType(args[1]);
            if (type == null) {
                reply(sender, TextFormatting.RED + "Unknown type: " + args[1]
                        + " (prot|sharp|mining|forge)");
                return;
            }
            int level;
            try {
                level = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                reply(sender, TextFormatting.RED + "Level must be a number, 0-20.");
                return;
            }
            level = Math.max(0, Math.min(20, level));
            UpgradeTracker.forceSet(type, level);
            reply(sender, TextFormatting.GREEN + args[1] + " forced to " + level
                    + " for this session.");
            return;
        }
        reply(sender, TextFormatting.RED + getUsage(sender));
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

    private static String shorten(String text) {
        return text.length() <= 48 ? text : text.substring(0, 48) + "...";
    }

    private static void reply(ICommandSender sender, String message) {
        sender.sendMessage(new TextComponentString(message));
    }
}
