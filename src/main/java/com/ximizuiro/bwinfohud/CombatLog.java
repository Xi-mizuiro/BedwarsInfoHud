package com.ximizuiro.bwinfohud;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * CSV combat log, one file per match (or per server connection in global mode).
 *
 * Files live in config/bwinfohud/combat and are written with a UTF-8 BOM so
 * Excel opens the Chinese header correctly. Every row is flushed immediately:
 * damage events are rare (at most a few per second), so the I/O cost is trivial
 * and a client crash cannot lose the fight we want to review.
 */
public final class CombatLog implements Closeable {

    private static final String HEADER =
            "时间,事件,攻击者,伤害,受前总血量,受后总血量,距离,来源,武器,备注";

    private final File directory;
    private final SimpleDateFormat fileFormat = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT);
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.ROOT);

    private Writer writer;
    private File file;
    private boolean disabled;

    public CombatLog(File gameDirectory) {
        this.directory = new File(gameDirectory, "config/bwinfohud/combat");
    }

    public void hit(CombatEvent event, int combo) {
        if (event == null) {
            return;
        }
        String note = combo > 0 ? "combo=" + combo : "";
        writeRow(event.time, "hit", event.attacker, event.damage, event.healthBefore, event.healthAfter,
                event.distance, event.source.id(), event.weapon, note);
    }

    public void death(long time, String killer, float windowDamage, int windowHits, int windowSeconds,
                      float sessionDamage) {
        death(time, killer, windowDamage, windowHits, windowSeconds, sessionDamage, false);
    }

    public void death(long time, String killer, float windowDamage, int windowHits, int windowSeconds,
                      float sessionDamage, boolean globalMode) {
        String note = globalMode
                ? "mode=global;hits=" + windowHits + ";total=" + format(sessionDamage)
                : "window=" + windowSeconds + "s;hits=" + windowHits + ";total=" + format(sessionDamage);
        writeRow(time, "death", killer, windowDamage, 0.0F, 0.0F, -1.0D, "death", "", note);
    }

    private void writeRow(long time, String event, String attacker, float damage, float healthBefore,
                          float healthAfter, double distance, String source, String weapon, String note) {
        if (disabled) {
            return;
        }
        if (!openIfNeeded()) {
            return;
        }
        StringBuilder row = new StringBuilder(96);
        row.append(escape(timeFormat.format(new Date(time)))).append(',');
        row.append(escape(event)).append(',');
        row.append(escape(attacker)).append(',');
        row.append(format(damage)).append(',');
        row.append(format(healthBefore)).append(',');
        row.append(format(healthAfter)).append(',');
        row.append(distance >= 0.0D ? format((float) distance) : "").append(',');
        row.append(escape(source)).append(',');
        row.append(escape(weapon)).append(',');
        row.append(escape(note));
        try {
            writer.write(row.toString());
            writer.write('\n');
            writer.flush();
        } catch (IOException e) {
            disable("write failed: " + e.getMessage());
        }
    }

    private boolean openIfNeeded() {
        if (writer != null) {
            return true;
        }
        if (disabled) {
            return false;
        }
        if (!directory.exists() && !directory.mkdirs()) {
            disable("cannot create " + directory.getAbsolutePath());
            return false;
        }
        String stamp = fileFormat.format(new Date());
        file = new File(directory, "combat-" + stamp + ".csv");
        int suffix = 1;
        while (file.exists()) {
            file = new File(directory, "combat-" + stamp + "-" + suffix + ".csv");
            suffix++;
        }
        try {
            writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(file, false), StandardCharsets.UTF_8));
            writer.write('\uFEFF');
            writer.write(HEADER);
            writer.write('\n');
            writer.flush();
            return true;
        } catch (IOException e) {
            disable("cannot open " + file.getAbsolutePath() + ": " + e.getMessage());
            return false;
        }
    }

    private void disable(String reason) {
        disabled = true;
        closeQuietly();
        System.err.println("[BedwarsInfoHud] combat log disabled: " + reason);
    }

    /** Absolute path of the current log, or an empty string when none was created. */
    public String currentPath() {
        return file == null ? "" : file.getAbsolutePath();
    }

    @Override
    public void close() {
        closeQuietly();
    }

    private void closeQuietly() {
        if (writer != null) {
            try {
                writer.flush();
            } catch (IOException ignored) {
                // The file is already unusable; closing below is best effort.
            }
            try {
                writer.close();
            } catch (IOException ignored) {
                // Nothing sensible left to do.
            }
            writer = null;
        }
    }

    /** Package visible so the smoke test can cover quoting. */
    static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        boolean quote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        if (!quote) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String format(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}