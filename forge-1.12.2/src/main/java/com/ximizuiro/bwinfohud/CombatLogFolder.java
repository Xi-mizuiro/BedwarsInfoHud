package com.ximizuiro.bwinfohud;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Opens the combat CSV folder in the system file manager.
 */
public final class CombatLogFolder {

    private static final String RELATIVE_PATH = "config/bwinfohud/combat";

    private CombatLogFolder() {
    }

    public static File directory(File gameDirectory) {
        return new File(gameDirectory, RELATIVE_PATH);
    }

    /**
     * Creates the folder when missing and opens it with the native file manager.
     * Returns false only when the folder cannot be created or no opener works.
     */
    public static boolean open(File gameDirectory) {
        if (gameDirectory == null) {
            return false;
        }
        File dir = directory(gameDirectory);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            return false;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String path = dir.getAbsolutePath();
        try {
            ProcessBuilder builder;
            if (os.contains("win")) {
                builder = new ProcessBuilder("explorer.exe", path);
            } else if (os.contains("mac")) {
                builder = new ProcessBuilder("open", path);
            } else if (os.contains("linux") || os.contains("unix")) {
                builder = new ProcessBuilder("xdg-open", path);
            } else {
                return openWithDesktop(dir);
            }
            builder.redirectErrorStream(true);
            builder.start();
            return true;
        } catch (IOException e) {
            return openWithDesktop(dir);
        }
    }

    private static boolean openWithDesktop(File dir) {
        try {
            if (!Desktop.isDesktopSupported()) {
                return false;
            }
            Desktop desktop = Desktop.getDesktop();
            if (!desktop.isSupported(Desktop.Action.OPEN)) {
                return false;
            }
            desktop.open(dir);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}