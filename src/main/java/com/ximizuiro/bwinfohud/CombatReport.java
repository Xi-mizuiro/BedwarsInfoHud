package com.ximizuiro.bwinfohud;

import net.minecraft.client.Minecraft;
import net.minecraft.command.ICommandSender;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds the localized combat report. All output stays client side: it is added
 * to the local chat HUD, never sent to the server.
 */
public final class CombatReport {

    private static final int TIMELINE_ROWS = 12;

    private CombatReport() {
    }

    public static void deathSummary(Minecraft mc, List<CombatEvent> window, long deathTime,
                                    int windowSeconds, Map<String, CombatStats.Totals> totals) {
        deathSummary(mc, window, deathTime, windowSeconds, totals, false);
    }

    public static void deathSummary(Minecraft mc, List<CombatEvent> window, long deathTime,
                                    int windowSeconds, Map<String, CombatStats.Totals> totals,
                                    boolean simulated) {
        deathSummary(mc, window, deathTime, windowSeconds, totals, simulated,
                HudConfig.SUMMARY_DETAILED);
    }

    public static void deathSummary(Minecraft mc, List<CombatEvent> window, long deathTime,
                                    int windowSeconds, Map<String, CombatStats.Totals> totals,
                                    boolean simulated, int summaryStyle) {
        deathSummary(mc, window, deathTime, windowSeconds, totals, simulated, summaryStyle, false);
    }

    public static void deathSummary(Minecraft mc, List<CombatEvent> window, long deathTime,
                                    int windowSeconds, Map<String, CombatStats.Totals> totals,
                                    boolean simulated, int summaryStyle, boolean globalLife) {
        deathSummary(mc, window, deathTime, windowSeconds, totals, simulated, summaryStyle,
                globalLife, -1.0F);
    }

    public static void deathSummary(Minecraft mc, List<CombatEvent> window, long deathTime,
                                    int windowSeconds, Map<String, CombatStats.Totals> totals,
                                    boolean simulated, int summaryStyle, boolean globalLife,
                                    float endHealth) {
        if (mc == null || mc.ingameGUI == null) {
            return;
        }
        long since = globalLife ? Long.MIN_VALUE : deathTime - windowSeconds * 1000L;
        CombatStats.Combo combo = CombatStats.longestMeleeCombo(window, since, deathTime);
        int hits = CombatStats.hitsInWindow(window, since, deathTime);
        float damage = CombatStats.damageInWindow(window, since, deathTime);
        String scope = globalLife
                ? tr("bwinfohud.combat.window.life", Integer.valueOf(hits), format(damage))
                : tr("bwinfohud.combat.window", Integer.valueOf(windowSeconds),
                Integer.valueOf(hits), format(damage));
        chat(mc, tr(simulated ? "bwinfohud.combat.header.simulated" : "bwinfohud.combat.header")
                + " " + scope);

        List<String> hitLines = summaryStyle == HudConfig.SUMMARY_COMPACT
                ? hitLines(window, since, deathTime, combo, mc, endHealth)
                : detailedHitLines(window, since, deathTime, deathTime, combo, mc, endHealth);
        if (hitLines.isEmpty()) {
            chat(mc, tr("bwinfohud.combat.hits.header") + " " + tr("bwinfohud.combat.empty"));
        } else {
            chat(mc, tr("bwinfohud.combat.hits.header"));
            for (int i = 0; i < hitLines.size(); i++) {
                chat(mc, hitLines.get(i));
            }
        }

        List<String> totalRows = totalLines(totals);
        if (!totalRows.isEmpty()) {
            chat(mc, tr(globalLife ? "bwinfohud.combat.total.header.life" : "bwinfohud.combat.total.header"));
            for (int i = 0; i < totalRows.size(); i++) {
                chat(mc, totalRows.get(i));
            }
        }
        chat(mc, tr("bwinfohud.combat.hint"));
    }

    /** Match-end summary: whole-match totals, printed once when the round ends. */
    public static void matchSummary(Minecraft mc, Map<String, CombatStats.Totals> totals) {
        if (mc == null || mc.ingameGUI == null) {
            return;
        }
        List<String> totalRows = totalLines(totals);
        if (totalRows.isEmpty()) {
            return;
        }
        chat(mc, tr("bwinfohud.combat.header") + " " + tr("bwinfohud.combat.match.title"));
        chat(mc, tr("bwinfohud.combat.match.stats",
                Integer.valueOf(CombatStats.totalHits(totals)),
                format(CombatStats.totalDamage(totals))));
        for (int i = 0; i < totalRows.size(); i++) {
            chat(mc, totalRows.get(i));
        }
    }

    public static void timeline(ICommandSender sender, List<CombatEvent> events, long deathTime,
                                int windowSeconds, int windowHits, float windowDamage,
                                Map<String, CombatStats.Totals> totals) {
        timeline(sender, events, deathTime, windowSeconds, windowHits, windowDamage, totals, false);
    }

    public static void timeline(ICommandSender sender, List<CombatEvent> events, long deathTime,
                                int windowSeconds, int windowHits, float windowDamage,
                                Map<String, CombatStats.Totals> totals, boolean globalLife) {
        timeline(sender, events, deathTime, windowSeconds, windowHits, windowDamage, totals,
                globalLife, -1.0F);
    }

    public static void timeline(ICommandSender sender, List<CombatEvent> events, long deathTime,
                                int windowSeconds, int windowHits, float windowDamage,
                                Map<String, CombatStats.Totals> totals, boolean globalLife,
                                float endHealth) {
        timeline(sender, events, deathTime, windowSeconds, windowHits, windowDamage, totals,
                globalLife, endHealth, 1);
    }

    public static void timeline(ICommandSender sender, List<CombatEvent> events, long deathTime,
                                int windowSeconds, int windowHits, float windowDamage,
                                Map<String, CombatStats.Totals> totals, boolean globalLife,
                                float endHealth, int page) {
        if (events == null || events.isEmpty()) {
            if (endHealth >= 0.0F) {
                reply(sender, tr("bwinfohud.combat.log.end", format(endHealth)));
            } else {
                reply(sender, tr("bwinfohud.combat.log.empty"));
            }
            return;
        }
        if (globalLife) {
            reply(sender, tr("bwinfohud.combat.window.life", Integer.valueOf(windowHits),
                    format(windowDamage)));
        } else {
            reply(sender, tr("bwinfohud.combat.log.header", Integer.valueOf(windowSeconds),
                    Integer.valueOf(windowHits), format(windowDamage)));
        }
        int total = events.size();
        int pages = pageCount(total);
        int current = clampPage(page, total);
        int start = (current - 1) * TIMELINE_ROWS;
        int end = Math.min(total, start + TIMELINE_ROWS);
        for (int i = start; i < end; i++) {
            CombatEvent event = events.get(i);
            reply(sender, eventLine(event, deathTime, false));
        }
        if (end >= total && endHealth >= 0.0F) {
            reply(sender, tr("bwinfohud.combat.log.end", format(endHealth)));
        }
        List<String> totalRows = totalLines(totals);
        if (!totalRows.isEmpty()) {
            reply(sender, tr(globalLife ? "bwinfohud.combat.total.header.life" : "bwinfohud.combat.total.header"));
            for (int i = 0; i < totalRows.size(); i++) {
                reply(sender, totalRows.get(i));
            }
        }
        reply(sender, pageFooter(current, pages));
    }

    static int pageCount(int totalEvents) {
        if (totalEvents <= 0) {
            return 1;
        }
        return (totalEvents + TIMELINE_ROWS - 1) / TIMELINE_ROWS;
    }

    static int clampPage(int page, int totalEvents) {
        int pages = pageCount(totalEvents);
        if (page < 1) {
            return 1;
        }
        return Math.min(page, pages);
    }

    private static IChatComponent pageFooter(int page, int pages) {
        ChatComponentText indicator = new ChatComponentText(
                tr("bwinfohud.combat.log.page", Integer.valueOf(page), Integer.valueOf(pages)));
        ChatStyle indicatorStyle = new ChatStyle();
        indicatorStyle.setColor(EnumChatFormatting.WHITE);
        indicator.setChatStyle(indicatorStyle);
        if (pages <= 1) {
            return indicator;
        }
        ChatComponentText line = new ChatComponentText("");
        line.appendSibling(pageButton("bwinfohud.combat.log.page.prev", page - 1, page > 1));
        line.appendSibling(new ChatComponentText(" "));
        line.appendSibling(indicator);
        line.appendSibling(new ChatComponentText(" "));
        line.appendSibling(pageButton("bwinfohud.combat.log.page.next", page + 1, page < pages));
        return line;
    }

    private static ChatComponentText pageButton(String key, int targetPage, boolean enabled) {
        ChatComponentText button = new ChatComponentText(tr(key));
        ChatStyle style = new ChatStyle();
        style.setColor(enabled ? EnumChatFormatting.YELLOW : EnumChatFormatting.DARK_GRAY);
        if (enabled) {
            style.setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                    "/bwih log " + targetPage));
        }
        button.setChatStyle(style);
        return button;
    }

    public static void sessionSummary(ICommandSender sender, Map<String, CombatStats.Totals> totals) {
        sessionSummary(sender, totals, false);
    }

    public static void sessionSummary(ICommandSender sender, Map<String, CombatStats.Totals> totals,
                                      boolean globalLife) {
        List<String> totalRows = totalLines(totals);
        if (totalRows.isEmpty()) {
            reply(sender, tr("bwinfohud.combat.log.empty"));
            return;
        }
        reply(sender, tr(globalLife ? "bwinfohud.combat.total.header.life" : "bwinfohud.combat.total.header"));
        for (int i = 0; i < totalRows.size(); i++) {
            reply(sender, totalRows.get(i));
        }
    }

    /**
     * One line per attacker / source, wrapped at hit boundaries to stay inside
     * the chat window. The hits that form the longest uninterrupted combo are
     * underlined with {@code §n}.
     */
    static List<String> hitLines(List<CombatEvent> window, long since, long until,
                                 CombatStats.Combo combo, Minecraft mc) {
        return hitLines(window, since, until, combo, mc, -1.0F);
    }

    static List<String> hitLines(List<CombatEvent> window, long since, long until,
                                 CombatStats.Combo combo, Minecraft mc, float endHealth) {
        List<String> lines = new ArrayList<String>();
        if (window == null || window.isEmpty()) {
            if (endHealth >= 0.0F) {
                lines.add(tr("bwinfohud.combat.log.end.compact", format(endHealth)));
            }
            return lines;
        }
        List<HitGroup> groups = new ArrayList<HitGroup>();
        boolean underline = combo != null && combo.hits >= 2;
        String lastKey = null;
        HitGroup group = null;
        for (int i = 0; i < window.size(); i++) {
            CombatEvent event = window.get(i);
            if (event.time < since || event.time > until) {
                continue;
            }
            String key = event.hasAttacker() ? "p:" + event.attacker : "s:" + event.source.id();
            if (!key.equals(lastKey)) {
                group = new HitGroup(key, displayName(event), event.hasAttacker());
                groups.add(group);
                lastKey = key;
            }
            boolean inCombo = underline && i >= combo.firstIndex && i <= combo.lastIndex;
            group.hits.add(new Hit(event.damage, inCombo));
        }

        int maxWidth = maxChatWidth(mc);
        for (int i = 0; i < groups.size(); i++) {
            appendGroupLines(lines, groups.get(i), mc, maxWidth);
        }
        if (endHealth >= 0.0F) {
            appendWrapped(lines, mc, tr("bwinfohud.combat.log.end.compact", format(endHealth)));
        }
        return lines;
    }

    private static String eventLine(CombatEvent event, long deathTime, boolean highlight) {
        String name = event.hasAttacker() ? "§e" + displayName(event) : "§7" + displayName(event);
        return tr(highlight ? "bwinfohud.combat.log.row.combo" : "bwinfohud.combat.log.row",
                formatSigned((event.time - deathTime) / 1000.0D),
                name,
                format(event.damage),
                format(event.healthBefore),
                format(event.healthAfter));
    }

    /**
     * Detailed death-summary hits use the same per-hit rows as /bwih log,
     * capped at the same number of recent hits to keep chat readable.
     */
    static List<String> detailedHitLines(List<CombatEvent> window, long since, long until,
                                         long deathTime, CombatStats.Combo combo, Minecraft mc) {
        return detailedHitLines(window, since, until, deathTime, combo, mc, -1.0F);
    }

    static List<String> detailedHitLines(List<CombatEvent> window, long since, long until,
                                         long deathTime, CombatStats.Combo combo, Minecraft mc,
                                         float endHealth) {
        List<String> lines = new ArrayList<String>();
        if (window == null || window.isEmpty()) {
            if (endHealth >= 0.0F) {
                appendWrapped(lines, mc, tr("bwinfohud.combat.log.end", format(endHealth)));
            }
            return lines;
        }
        List<Integer> indices = new ArrayList<Integer>();
        for (int i = 0; i < window.size(); i++) {
            long time = window.get(i).time;
            if (time >= since && time <= until) {
                indices.add(Integer.valueOf(i));
            }
        }
        int total = indices.size();
        int shown = Math.min(total, TIMELINE_ROWS);
        int start = total - shown;
        boolean underline = combo != null && combo.hits >= 2;
        for (int k = start; k < total; k++) {
            int i = indices.get(k).intValue();
            CombatEvent event = window.get(i);
            boolean inCombo = underline && i >= combo.firstIndex && i <= combo.lastIndex;
            appendWrapped(lines, mc, eventLine(event, deathTime, inCombo));
        }
        if (start > 0) {
            lines.add(tr("bwinfohud.combat.log.more", Integer.valueOf(start)));
        }
        if (endHealth >= 0.0F) {
            appendWrapped(lines, mc, tr("bwinfohud.combat.log.end", format(endHealth)));
        }
        return lines;
    }

    private static void appendWrapped(List<String> lines, Minecraft mc, String line) {
        int maxWidth = maxChatWidth(mc);
        if (textWidth(mc, line) <= maxWidth) {
            lines.add(line);
            return;
        }
        if (mc != null && mc.fontRendererObj != null) {
            List<String> wrapped = mc.fontRendererObj.listFormattedStringToWidth(line, maxWidth);
            if (wrapped != null && !wrapped.isEmpty()) {
                lines.addAll(wrapped);
                return;
            }
        }
        lines.add(line);
    }

    private static void appendGroupLines(List<String> lines, HitGroup group, Minecraft mc, int maxWidth) {
        StringBuilder line = new StringBuilder();
        line.append(group.player ? "§e" : "§7").append(group.name).append(' ');
        boolean first = true;
        for (int i = 0; i < group.hits.size(); i++) {
            Hit hit = group.hits.get(i);
            String token = hit.combo ? "§n§c" + format(hit.damage) + "§r" : "§c" + format(hit.damage);
            String separator = first ? "" : "§8 → ";
            if (!first && textWidth(mc, line.toString() + separator + token) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder("§8  ... ");
                separator = "";
            }
            line.append(separator).append(token);
            first = false;
        }
        lines.add(line.toString());
    }

    /** Leave a few pixels between the longest line and the chat background edge. */
    private static int maxChatWidth(Minecraft mc) {
        int width = 0;
        if (mc != null && mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
            width = mc.ingameGUI.getChatGUI().getChatWidth();
        }
        if (width <= 0) {
            width = 320;
        }
        return Math.max(160, width - 12);
    }

    private static int textWidth(Minecraft mc, String text) {
        if (mc != null && mc.fontRendererObj != null) {
            int width = mc.fontRendererObj.getStringWidth(text);
            if (width > 0) {
                return width;
            }
        }
        int width = 0;
        boolean code = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§') {
                code = true;
                continue;
            }
            if (code) {
                code = false;
                continue;
            }
            width += c > 0x2E80 ? 2 : 1;
        }
        return width * 6;
    }

    /** One line per attacker / source, so a long total never runs off the chat box. */
    static List<String> totalLines(Map<String, CombatStats.Totals> totals) {
        List<String> lines = new ArrayList<String>();
        List<Row> rows = buildTotalRows(totals);
        if (rows.isEmpty()) {
            return lines;
        }
        float total = CombatStats.totalDamage(totals);
        for (int i = 0; i < rows.size(); i++) {
            StringBuilder builder = new StringBuilder();
            appendRow(builder, rows.get(i), total);
            lines.add(builder.toString());
        }
        return lines;
    }

    private static List<Row> buildTotalRows(Map<String, CombatStats.Totals> totals) {
        List<Row> rows = new ArrayList<Row>();
        if (totals == null || totals.isEmpty()) {
            return rows;
        }
        float total = CombatStats.totalDamage(totals);
        if (total <= 0.0F) {
            return rows;
        }
        List<CombatStats.Tally> tallies = CombatStats.sortedTotals(totals);
        for (int i = 0; i < tallies.size(); i++) {
            CombatStats.Tally tally = tallies.get(i);
            rows.add(new Row(tally.name, tally.damage, tally.hits, true));
        }
        for (Map.Entry<String, CombatStats.Totals> entry : totals.entrySet()) {
            String key = entry.getKey();
            if (!CombatStats.isBucketKey(key)) {
                continue;
            }
            String label = bucketLabel(key);
            float damage = entry.getValue().damage;
            if (label != null && damage > 0.0F) {
                rows.add(new Row(label, damage, 0, false));
            }
        }
        sort(rows);

        int shown = Math.min(rows.size(), 4);
        List<Row> result = new ArrayList<Row>();
        for (int i = 0; i < shown; i++) {
            result.add(rows.get(i));
        }
        if (rows.size() > shown) {
            float rest = 0.0F;
            for (int i = shown; i < rows.size(); i++) {
                rest += rows.get(i).damage;
            }
            if (rest > 0.0F) {
                result.add(new Row(tr("bwinfohud.combat.other"), rest, 0, false));
            }
        }
        return result;
    }

    private static void appendRow(StringBuilder builder, Row row, float total) {
        double percent = total <= 0.0F ? 0.0D : row.damage * 100.0D / total;
        builder.append(row.player ? "§e" : "§7").append(row.name).append(' ')
                .append("§c").append(format(row.damage))
                .append("§8(§7").append(Math.round(percent)).append("%§8)");
    }

    private static String displayName(CombatEvent event) {
        if (event.hasAttacker()) {
            return event.attacker;
        }
        if (event.source.kind() == CombatEvent.Source.Kind.ENVIRONMENT) {
            return tr("bwinfohud.combat.env");
        }
        if (event.source.kind() == CombatEvent.Source.Kind.UNKNOWN) {
            return tr("bwinfohud.combat.unknown");
        }
        return sourceName(event.source);
    }

    private static String bucketLabel(String key) {
        if (CombatStats.KEY_ENVIRONMENT.equals(key)) {
            return tr("bwinfohud.combat.env");
        }
        if (CombatStats.KEY_UNKNOWN.equals(key)) {
            return tr("bwinfohud.combat.unknown");
        }
        if (key.startsWith(CombatStats.KEY_SOURCE_PREFIX)) {
            String id = key.substring(CombatStats.KEY_SOURCE_PREFIX.length());
            for (CombatEvent.Source source : CombatEvent.Source.values()) {
                if (source.id().equals(id)) {
                    return sourceName(source);
                }
            }
        }
        return null;
    }

    private static String sourceName(CombatEvent.Source source) {
        return tr("bwinfohud.combat.source." + source.id());
    }

    private static void sort(List<Row> rows) {
        Collections.sort(rows, new Comparator<Row>() {
            @Override
            public int compare(Row a, Row b) {
                return a.damage == b.damage ? 0 : (a.damage > b.damage ? -1 : 1);
            }
        });
    }

    private static String format(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** "-2.8" / "+0.0" relative seconds for the timeline. */
    private static String formatSigned(double seconds) {
        if (seconds > -0.05D && seconds < 0.05D) {
            return "0.0";
        }
        return String.format(Locale.ROOT, "%.1f", seconds);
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

    private static void chat(Minecraft mc, String line) {
        mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText(line));
    }

    private static void reply(ICommandSender sender, String line) {
        reply(sender, new ChatComponentText(line));
    }

    private static void reply(ICommandSender sender, IChatComponent line) {
        sender.addChatMessage(line);
    }

    /** One aggregated line item, used for both the window and the session table. */
    private static final class Row {
        final String name;
        final float damage;
        final int hits;
        final boolean player;

        Row(String name, float damage, int hits, boolean player) {
            this.name = name;
            this.damage = damage;
            this.hits = hits;
            this.player = player;
        }
    }

    /** All hits from one attacker / source, printed on their own chat line. */
    private static final class HitGroup {
        final String key;
        final String name;
        final boolean player;
        final List<Hit> hits = new ArrayList<Hit>();

        HitGroup(String key, String name, boolean player) {
            this.key = key;
            this.name = name;
            this.player = player;
        }
    }

    private static final class Hit {
        final float damage;
        final boolean combo;

        Hit(float damage, boolean combo) {
            this.damage = damage;
            this.combo = combo;
        }
    }
}