package com.fencing.scores.desktop.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.io.InputStream;
import java.io.OutputStream;

public final class DesktopPaths {
    private DesktopPaths() {}

    public static Path userHome() {
        String configured = System.getProperty("user.home");
        Path home = configured == null || configured.isBlank()
                ? Path.of(".").toAbsolutePath()
                : Path.of(configured).toAbsolutePath();
        return Files.isDirectory(home) ? home : home.getParent();
    }

    public static Path defaultDataDirectory() {
        Path preferences = preferencesFile();
        Path directory = null;
        if (Files.isRegularFile(preferences)) {
            Properties properties = new Properties();
            try (InputStream input = Files.newInputStream(preferences)) {
                properties.load(input);
                String saved = properties.getProperty("lastDataDirectory");
                if (saved != null && !saved.isBlank()) directory = Path.of(saved);
            } catch (Exception ignored) {
            }
        }
        if (directory == null) {
            directory = isWindows()
                    ? userHome().resolve("Documents").resolve("Fencing_scores")
                    : userHome();
        }
        try {
            Files.createDirectories(directory);
        } catch (IOException error) {
            throw new IllegalStateException(
                    "Cannot create default data directory: " + directory, error);
        }
        return directory;
    }

    public static void rememberDataDirectory(Path directory) {
        if (directory == null) return;
        try {
            Files.createDirectories(appStateDirectory());
            Path preferencesFile = preferencesFile();
            Properties properties = new Properties();
            if (Files.isRegularFile(preferencesFile)) {
                try (InputStream input = Files.newInputStream(preferencesFile)) {
                    properties.load(input);
                }
            }
            properties.setProperty("lastDataDirectory", directory.toAbsolutePath().toString());
            try (OutputStream output = Files.newOutputStream(preferencesFile)) {
                properties.store(output, "Fencing Scores desktop preferences");
            }
        } catch (IOException error) {
            throw new IllegalStateException(
                    "Cannot save the last data directory", error);
        }
    }

    private static Path preferencesFile() {
        return appStateDirectory().resolve("desktop.properties");
    }

    public static Path appStateDirectory() {
        return userHome().resolve(".fencing-scores");
    }

    public static Path diagnosticsFile() {
        return appStateDirectory().resolve("desktop-debug.log");
    }

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public static boolean isLinux() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
    }
}
