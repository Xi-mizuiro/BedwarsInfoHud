package com.ximizuiro.bwinfohud;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * User defined upgrade aliases loaded from config/bwinfohud/aliases.txt.
 *
 * Deliberately free of Minecraft classes so the parser and file format can be
 * tested headless. Edits are written immediately and published as an immutable
 * snapshot so the chat / sidebar parsing path stays allocation free.
 */
public final class UpgradeAliases {

    public static final int MAX_ENTRIES = 64;
    public static final int MIN_LENGTH = 2;
    public static final int MAX_LENGTH = 32;
    public static final int LEVEL_AUTO = 0;
    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 20;

    public enum AddResult {
        ADDED, UPDATED, EMPTY, TOO_SHORT, TOO_LONG, INVALID_CHAR, INVALID_LEVEL, LIMIT, SAVE_FAILED
    }

    public enum RemoveResult {
        REMOVED, NOT_FOUND, SAVE_FAILED
    }

    /** Summary of a clipboard/file text import. */
    public static final class ImportResult {
        public final int added;
        public final int updated;
        public final int ignored;
        public final boolean limitReached;
        public final boolean saveFailed;

        ImportResult(int added, int updated, int ignored, boolean limitReached, boolean saveFailed) {
            this.added = added;
            this.updated = updated;
            this.ignored = ignored;
            this.limitReached = limitReached;
            this.saveFailed = saveFailed;
        }
    }

    public static final class Entry {
        public final UpgradeParser.Type type;
        /** Normalized display text: color codes removed and outer whitespace trimmed. */
        public final String text;
        /** 0 = read the level from the message, 1..20 = fixed level. */
        public final int level;
        /** Lowercase matching form, built with the same numeral normalization as chat. */
        final String normalized;

        Entry(UpgradeParser.Type type, String text, int level) {
            this.type = type;
            this.text = text;
            this.level = level;
            this.normalized = normalizeForMatch(text);
        }
    }

    private static final Object LOCK = new Object();
    private static volatile List<Entry> active = Collections.emptyList();
    private static File file;

    private UpgradeAliases() {
    }

    /** Loads a fresh snapshot from disk. Missing or unreadable files simply yield no aliases. */
    public static void load(File source) {
        synchronized (LOCK) {
            file = source;
            List<Entry> loaded = new ArrayList<Entry>();
            if (source != null && source.isFile()) {
                BufferedReader reader = null;
                try {
                    reader = new BufferedReader(new InputStreamReader(
                            new FileInputStream(source), StandardCharsets.UTF_8));
                    String line;
                    while ((line = reader.readLine()) != null && loaded.size() < MAX_ENTRIES) {
                        Entry parsed = parseEntry(line);
                        if (parsed != null) {
                            upsert(loaded, parsed.type, parsed.text, parsed.level);
                        }
                    }
                } catch (IOException ignored) {
                    // A broken alias file must never stop the HUD from loading.
                } finally {
                    if (reader != null) {
                        try {
                            reader.close();
                        } catch (IOException ignored) {
                            // Nothing useful to do on close failure.
                        }
                    }
                }
            }
            active = Collections.unmodifiableList(loaded);
        }
    }

    private static Entry parseEntry(String rawLine) {
        if (rawLine == null) {
            return null;
        }
        String line = rawLine.trim();
        if (line.isEmpty() || line.startsWith("#")) {
            return null;
        }
        int eq = line.indexOf('=');
        if (eq <= 0 || eq == line.length() - 1) {
            return null;
        }
        UpgradeParser.Type type = parseType(line.substring(0, eq));
        if (type == null) {
            return null;
        }
        String rest = line.substring(eq + 1).trim();
        int level = LEVEL_AUTO;
        int bar = rest.lastIndexOf('|');
        if (bar >= 0) {
            String levelText = rest.substring(bar + 1).trim();
            rest = rest.substring(0, bar).trim();
            try {
                level = Integer.parseInt(levelText);
            } catch (NumberFormatException e) {
                return null;
            }
            if (level < MIN_LEVEL || level > MAX_LEVEL) {
                return null;
            }
        }
        String text = normalizeAliasText(rest);
        if (validateText(text) != null) {
            return null;
        }
        return new Entry(type, text, level);
    }

    private static void upsert(List<Entry> target, UpgradeParser.Type type, String text, int level) {
        String normalized = normalizeForMatch(text);
        for (int i = 0; i < target.size(); i++) {
            Entry existing = target.get(i);
            if (existing.type == type && existing.normalized.equals(normalized)) {
                target.set(i, new Entry(type, text, level));
                return;
            }
        }
        target.add(new Entry(type, text, level));
    }

    /** Immutable snapshot; safe to read from any thread without locking. */
    static List<Entry> snapshot() {
        return active;
    }

    public static boolean isEmpty() {
        return active.isEmpty();
    }

    public static List<Entry> all() {
        return active;
    }

    public static File file() {
        return file;
    }

    /**
     * Adds an alias or updates the level of an existing one. The file is written
     * before the new snapshot is published so a failed save never leaves memory
     * and disk out of sync.
     */
    public static AddResult add(UpgradeParser.Type type, String rawText, int level) {
        if (type == null || level < LEVEL_AUTO || level > MAX_LEVEL) {
            return AddResult.INVALID_LEVEL;
        }
        String text = normalizeAliasText(rawText);
        AddResult invalid = validateText(text);
        if (invalid != null) {
            return invalid;
        }
        synchronized (LOCK) {
            List<Entry> next = new ArrayList<Entry>(active);
            String normalized = normalizeForMatch(text);
            boolean updated = false;
            for (int i = 0; i < next.size(); i++) {
                Entry existing = next.get(i);
                if (existing.type == type && existing.normalized.equals(normalized)) {
                    next.set(i, new Entry(type, text, level));
                    updated = true;
                    break;
                }
            }
            if (!updated) {
                if (next.size() >= MAX_ENTRIES) {
                    return AddResult.LIMIT;
                }
                next.add(new Entry(type, text, level));
            }
            if (!saveLocked(next)) {
                return AddResult.SAVE_FAILED;
            }
            active = Collections.unmodifiableList(next);
            return updated ? AddResult.UPDATED : AddResult.ADDED;
        }
    }

    /**
     * Adds or replaces one alias, used by the editor. When the original key
     * changed, the old entry is removed in the same save so renaming an alias
     * never leaves a duplicate behind.
     */
    public static AddResult replace(UpgradeParser.Type oldType, String oldRawText,
                                    UpgradeParser.Type newType, String newRawText, int newLevel) {
        if (newType == null || newLevel < LEVEL_AUTO || newLevel > MAX_LEVEL) {
            return AddResult.INVALID_LEVEL;
        }
        String text = normalizeAliasText(newRawText);
        AddResult invalid = validateText(text);
        if (invalid != null) {
            return invalid;
        }
        String oldNormalized = normalizeForMatch(normalizeAliasText(oldRawText));
        String newNormalized = normalizeForMatch(text);
        synchronized (LOCK) {
            List<Entry> next = new ArrayList<Entry>(active);
            int oldIndex = -1;
            if (oldType != null && !oldNormalized.isEmpty()) {
                for (int i = 0; i < next.size(); i++) {
                    Entry existing = next.get(i);
                    if (existing.type == oldType && existing.normalized.equals(oldNormalized)) {
                        oldIndex = i;
                        break;
                    }
                }
            }
            int newIndex = -1;
            for (int i = 0; i < next.size(); i++) {
                Entry existing = next.get(i);
                if (existing.type == newType && existing.normalized.equals(newNormalized)) {
                    newIndex = i;
                    break;
                }
            }
            boolean updated = false;
            if (newIndex >= 0) {
                if (oldIndex >= 0 && oldIndex != newIndex) {
                    next.remove(oldIndex);
                    if (oldIndex < newIndex) {
                        newIndex--;
                    }
                }
                next.set(newIndex, new Entry(newType, text, newLevel));
                updated = true;
            } else if (oldIndex >= 0) {
                next.set(oldIndex, new Entry(newType, text, newLevel));
                updated = true;
            } else {
                if (next.size() >= MAX_ENTRIES) {
                    return AddResult.LIMIT;
                }
                next.add(new Entry(newType, text, newLevel));
            }
            if (!saveLocked(next)) {
                return AddResult.SAVE_FAILED;
            }
            active = Collections.unmodifiableList(next);
            return updated ? AddResult.UPDATED : AddResult.ADDED;
        }
    }

    /** Serializes all aliases in the aliases.txt format for clipboard sharing. */
    public static String exportText() {
        List<Entry> snapshot = active;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < snapshot.size(); i++) {
            if (out.length() > 0) {
                out.append("\r\n");
            }
            Entry entry = snapshot.get(i);
            out.append(typeId(entry.type)).append('=').append(entry.text);
            if (entry.level > 0) {
                out.append('|').append(entry.level);
            }
        }
        return out.toString();
    }

    /**
     * Parses aliases.txt style lines from clipboard text and merges them into
     * the current list. Existing entries with the same type and text are
     * updated; invalid lines are ignored instead of aborting the whole import.
     */
    public static ImportResult importText(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return new ImportResult(0, 0, 0, false, false);
        }
        String[] lines = rawText.split("\\r?\\n");
        int added = 0;
        int updated = 0;
        int ignored = 0;
        boolean limitReached = false;
        synchronized (LOCK) {
            List<Entry> next = new ArrayList<Entry>(active);
            for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
                String line = lines[lineIndex].trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                Entry parsed = parseEntry(line);
                if (parsed == null) {
                    ignored++;
                    continue;
                }
                int existingIndex = -1;
                for (int i = 0; i < next.size(); i++) {
                    Entry existing = next.get(i);
                    if (existing.type == parsed.type && existing.normalized.equals(parsed.normalized)) {
                        existingIndex = i;
                        break;
                    }
                }
                if (existingIndex >= 0) {
                    next.set(existingIndex, parsed);
                    updated++;
                } else if (next.size() >= MAX_ENTRIES) {
                    limitReached = true;
                    ignored++;
                } else {
                    next.add(parsed);
                    added++;
                }
            }
            if (added == 0 && updated == 0) {
                return new ImportResult(0, 0, ignored, limitReached, false);
            }
            if (!saveLocked(next)) {
                return new ImportResult(added, updated, ignored, limitReached, true);
            }
            active = Collections.unmodifiableList(next);
            return new ImportResult(added, updated, ignored, limitReached, false);
        }
    }

    public static RemoveResult remove(UpgradeParser.Type type, String rawText) {
        if (type == null) {
            return RemoveResult.NOT_FOUND;
        }
        String normalized = normalizeForMatch(normalizeAliasText(rawText));
        synchronized (LOCK) {
            List<Entry> next = new ArrayList<Entry>(active);
            boolean removed = false;
            for (int i = 0; i < next.size(); i++) {
                Entry existing = next.get(i);
                if (existing.type == type && existing.normalized.equals(normalized)) {
                    next.remove(i);
                    removed = true;
                    break;
                }
            }
            if (!removed) {
                return RemoveResult.NOT_FOUND;
            }
            if (!saveLocked(next)) {
                return RemoveResult.SAVE_FAILED;
            }
            active = Collections.unmodifiableList(next);
            return RemoveResult.REMOVED;
        }
    }

    /** Removes every alias. Returns the number removed, or -1 when saving fails. */
    public static int clearAll() {
        synchronized (LOCK) {
            int removed = active.size();
            List<Entry> empty = Collections.emptyList();
            if (!saveLocked(empty)) {
                return -1;
            }
            active = empty;
            return removed;
        }
    }

    /** Strips Minecraft color codes and outer whitespace. */
    public static String normalizeAliasText(String raw) {
        return UpgradeParser.stripColor(raw == null ? "" : raw).trim();
    }

    static String normalizeForMatch(String text) {
        return UpgradeParser.normalizeNumerals(UpgradeParser.stripColor(
                text == null ? "" : text)).trim().toLowerCase(Locale.ROOT);
    }

    private static AddResult validateText(String text) {
        if (text.isEmpty()) {
            return AddResult.EMPTY;
        }
        int length = text.codePointCount(0, text.length());
        if (length < MIN_LENGTH) {
            return AddResult.TOO_SHORT;
        }
        if (length > MAX_LENGTH) {
            return AddResult.TOO_LONG;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 0x20 || c == 0x7F || c == '=' || c == '|') {
                return AddResult.INVALID_CHAR;
            }
        }
        return null;
    }

    static UpgradeParser.Type parseType(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if ("protection".equals(value) || "prot".equals(value) || "保护".equals(value)) {
            return UpgradeParser.Type.PROTECTION;
        }
        if ("sharpness".equals(value) || "sharp".equals(value) || "锋利".equals(value)) {
            return UpgradeParser.Type.SHARPNESS;
        }
        if ("mining".equals(value) || "haste".equals(value) || "挖掘".equals(value)) {
            return UpgradeParser.Type.MINING;
        }
        if ("forge".equals(value) || "熔炉".equals(value)) {
            return UpgradeParser.Type.FORGE;
        }
        return null;
    }

    public static String typeId(UpgradeParser.Type type) {
        if (type == null) {
            return "";
        }
        switch (type) {
            case PROTECTION:
                return "protection";
            case SHARPNESS:
                return "sharpness";
            case MINING:
                return "mining";
            case FORGE:
            default:
                return "forge";
        }
    }

    private static boolean saveLocked(List<Entry> entries) {
        if (file == null) {
            return false;
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            return false;
        }
        BufferedWriter writer = null;
        try {
            writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(file), StandardCharsets.UTF_8));
            writer.write("# BedwarsInfoHud custom upgrade aliases\r\n");
            writer.write("# Format: type=alias (auto level) or type=alias|level (fixed 1-20)\r\n");
            writer.write("# Types: protection, sharpness, mining, forge\r\n");
            for (Entry entry : entries) {
                writer.write(typeId(entry.type));
                writer.write('=');
                writer.write(entry.text);
                if (entry.level > 0) {
                    writer.write('|');
                    writer.write(Integer.toString(entry.level));
                }
                writer.write("\r\n");
            }
            writer.flush();
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (IOException ignored) {
                    // The write result has already been decided above.
                }
            }
        }
    }
}